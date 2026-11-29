package main

import (
	"context"
	"errors"
	"fmt"
	"net/http"
	"os"
	"os/signal"
	"syscall"
	"time"

	"github.com/joho/godotenv"
	core_email "github.com/poponyas/Tonight/internal/core/email"
	core_logger "github.com/poponyas/Tonight/internal/core/logger"
	core_middlewares "github.com/poponyas/Tonight/internal/core/middlewares"
	core_postgres_pool "github.com/poponyas/Tonight/internal/core/repository/postgres"
	core_password "github.com/poponyas/Tonight/internal/core/security/password"
	core_token "github.com/poponyas/Tonight/internal/core/security/token"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
	auth_service "github.com/poponyas/Tonight/internal/feature/auth/service"
	auth_transport "github.com/poponyas/Tonight/internal/feature/auth/transport"
	catalog_repository "github.com/poponyas/Tonight/internal/feature/catalog/repository"
	catalog_service "github.com/poponyas/Tonight/internal/feature/catalog/service"
	catalog_transport "github.com/poponyas/Tonight/internal/feature/catalog/transport"
	"go.uber.org/zap"
)

const (
	apiPrefix = "/api/v1"
)

func main() {
	if err := run(); err != nil {
		fmt.Fprintln(os.Stderr, err)
		os.Exit(1)
	}
}

func run() error {
	if err := godotenv.Load(".env"); err != nil {
		fmt.Println("can't load .env file: %w", err)
	}

	ctx, stop := signal.NotifyContext(
		context.Background(),
		syscall.SIGTERM,
		syscall.SIGINT,
	)
	defer stop()

	address := os.Getenv("HTTP_ADDR")
	if address == "" {
		return errors.New("HTTP_ADDR is required")
	}

	loggerConfig, err := core_logger.NewConfig()
	if err != nil {
		return fmt.Errorf("load logger config: %w", err)
	}

	logger, err := core_logger.NewLogger(loggerConfig)
	if err != nil {
		return fmt.Errorf("initialize logger: %w", err)
	}
	defer logger.Close()

	postgresConfig, err := core_postgres_pool.NewConfig()
	if err != nil {
		return fmt.Errorf("load postgres config: %w", err)
	}

	pool, err := core_postgres_pool.NewPool(ctx, postgresConfig)
	if err != nil {
		return fmt.Errorf("initialize postgres pool: %w", err)
	}
	defer pool.Pool.Close()

	router := http.NewServeMux()
	apiRouter := http.NewServeMux()
	router.Handle(
		apiPrefix+"/",
		http.StripPrefix(apiPrefix, apiRouter),
	)

	// ------------------------------------- REGISTRATION -----------------------------------------
	passwordHasher, err := core_password.NewHasher(core_password.DefaultConfig())
	if err != nil {
		return fmt.Errorf("initialize password hasher: %w", err)
	}
	emailConfig, err := core_email.NewConfig()
	if err != nil {
		return fmt.Errorf("load SMTP config: %w", err)
	}
	emailSender, err := core_email.NewSender(emailConfig)
	if err != nil {
		return fmt.Errorf("initialize email sender: %w", err)
	}
	jwtConfig, err := core_token.NewJWTConfig()
	if err != nil {
		return fmt.Errorf("load JWT config: %w", err)
	}
	tokenManager, err := core_token.NewManager(jwtConfig)
	if err != nil {
		return fmt.Errorf("initialize token manager: %w", err)
	}
	authService, err := auth_service.NewAuthService(
		auth_repository.NewAuthRepository(pool),
		passwordHasher,
		emailSender,
		tokenManager,
	)
	if err != nil {
		return fmt.Errorf("initialize registration service: %w", err)
	}
	authTransport := auth_transport.NewAuthHTTPTransport(authService)

	apiRouter.HandleFunc("POST /auth/registration/start", authTransport.StartRegistration)
	apiRouter.HandleFunc("POST /auth/registration/verify", authTransport.UserSendCode)
	apiRouter.HandleFunc("POST /auth/registration/resend", authTransport.ResendCode)
	apiRouter.HandleFunc("POST /auth/registration/complete", authTransport.CompleteRegistration)
	apiRouter.HandleFunc("POST /auth/login", authTransport.Login)
	apiRouter.HandleFunc("POST /auth/refresh", authTransport.RefreshToken)
	apiRouter.Handle("POST /auth/logout", core_middlewares.Auth(authService)(http.HandlerFunc(authTransport.Logout)))
	apiRouter.Handle("GET /auth/session", core_middlewares.Auth(authService)(http.HandlerFunc(authTransport.CurrentSession)))
	// --------------------------------------------------------------------------------------------

	// ------------------------------------- CATALOGS ---------------------------------------------

	catalogService := catalog_service.NewCatalogService(
		catalog_repository.NewCatalogRepository(pool),
	)
	catalogTransport := catalog_transport.NewHTTPTransportCatalog(catalogService)
	apiRouter.HandleFunc("GET /cities", catalogTransport.GetCities)
	apiRouter.HandleFunc("GET /categories", catalogTransport.GetCategories)
	apiRouter.HandleFunc("GET /interests", catalogTransport.GetInterests)

	handler := core_middlewares.RequestID(
		core_middlewares.Logger(logger)(
			core_middlewares.Tracer(
				core_middlewares.Recover(router),
			),
		),
	)

	// --------------------------------------------------------------------------------------------

	server := &http.Server{
		Addr:              address,
		Handler:           handler,
		ReadHeaderTimeout: 5 * time.Second,
		ReadTimeout:       15 * time.Second,
		WriteTimeout:      15 * time.Second,
		IdleTimeout:       60 * time.Second,
	}

	defer server.Close()

	serveErrors := make(chan error, 1)

	logger.Info("HTTP server starting", zap.String("address", address))

	go func() {
		serveErrors <- server.ListenAndServe()
	}()

	select {
	case err := <-serveErrors:
		if errors.Is(err, http.ErrServerClosed) {
			return nil
		}
		return fmt.Errorf("serve HTTP: %w", err)

	case <-ctx.Done():
		logger.Info("HTTP server shutting down")

		shutdownCtx, cancel := context.WithTimeout(
			context.Background(),
			10*time.Second,
		)
		defer cancel()

		if err := server.Shutdown(shutdownCtx); err != nil {
			return fmt.Errorf("shutdown HTTP server: %w", err)
		}

		err := <-serveErrors
		if !errors.Is(err, http.ErrServerClosed) {
			return fmt.Errorf("serve HTTP: %w", err)
		}

		return nil
	}
}
