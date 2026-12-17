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
	core_s3 "github.com/poponyas/Tonight/internal/core/storage/s3"
	recommendationpb "github.com/poponyas/Tonight/internal/feature/activities/recommendationpb"
	activities_repository "github.com/poponyas/Tonight/internal/feature/activities/repository"
	activities_service "github.com/poponyas/Tonight/internal/feature/activities/service"
	activities_transport "github.com/poponyas/Tonight/internal/feature/activities/transport"
	auth_repository "github.com/poponyas/Tonight/internal/feature/auth/repository"
	auth_service "github.com/poponyas/Tonight/internal/feature/auth/service"
	auth_transport "github.com/poponyas/Tonight/internal/feature/auth/transport"
	catalog_repository "github.com/poponyas/Tonight/internal/feature/catalog/repository"
	catalog_service "github.com/poponyas/Tonight/internal/feature/catalog/service"
	catalog_transport "github.com/poponyas/Tonight/internal/feature/catalog/transport"
	"github.com/poponyas/Tonight/internal/feature/chat/chatpb"
	activity_chat_repository "github.com/poponyas/Tonight/internal/feature/chat/repository"
	activity_chat_service "github.com/poponyas/Tonight/internal/feature/chat/service"
	activity_chat_transport "github.com/poponyas/Tonight/internal/feature/chat/transport"
	profile_repository "github.com/poponyas/Tonight/internal/feature/profile/repository"
	profile_service "github.com/poponyas/Tonight/internal/feature/profile/service"
	profile_transport "github.com/poponyas/Tonight/internal/feature/profile/transport"
	"go.uber.org/zap"
	"google.golang.org/grpc"
	"google.golang.org/grpc/credentials/insecure"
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
	if err := godotenv.Load(".env"); err != nil && !errors.Is(err, os.ErrNotExist) {
		return fmt.Errorf("load .env file: %w", err)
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
	router.HandleFunc("GET /healthz", func(rw http.ResponseWriter, r *http.Request) {
		pingCtx, cancel := context.WithTimeout(r.Context(), time.Second)
		defer cancel()
		if err := pool.Pool.Ping(pingCtx); err != nil {
			rw.WriteHeader(http.StatusServiceUnavailable)
			return
		}
		rw.WriteHeader(http.StatusNoContent)
	})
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
	passwordResetCtx, stopPasswordReset := context.WithCancel(context.Background())
	passwordResetDone := make(chan struct{})
	go func() {
		defer close(passwordResetDone)
		authService.RunPasswordResetSender(passwordResetCtx, logger)
	}()
	defer func() {
		stopPasswordReset()
		<-passwordResetDone
	}()
	authTransport := auth_transport.NewAuthHTTPTransport(authService)

	apiRouter.HandleFunc("POST /auth/registration/start", authTransport.StartRegistration)
	apiRouter.HandleFunc("POST /auth/registration/verify", authTransport.UserSendCode)
	apiRouter.HandleFunc("POST /auth/registration/resend", authTransport.ResendCode)
	apiRouter.HandleFunc("POST /auth/registration/complete", authTransport.CompleteRegistration)
	apiRouter.HandleFunc("POST /auth/password-reset/start", authTransport.StartPasswordReset)
	apiRouter.HandleFunc("POST /auth/password-reset/complete", authTransport.CompletePasswordReset)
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

	// --------------------------------------------------------------------------------------------

	// ------------------------------------- PROFILES ---------------------------------------------
	s3Config, err := core_s3.NewConfig()
	if err != nil {
		return fmt.Errorf("load S3 config: %w", err)
	}
	s3Client, err := core_s3.NewClient(ctx, s3Config)
	if err != nil {
		return fmt.Errorf("initialize S3 client: %w", err)
	}
	profileTransport := profile_transport.NewHTTPProfileTransport(
		profile_service.NewProfileService(
			profile_repository.NewProfileRepository(pool),
			s3Client,
		),
	)

	apiRouter.Handle("GET /profile", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.GetProfile)))
	apiRouter.Handle("GET /profiles/{user_id}", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.GetOtherProfile)))
	apiRouter.Handle("PATCH /profile", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.PatchProfile)))
	apiRouter.Handle("DELETE /profile/account", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.DeleteProfile)))
	apiRouter.Handle("PUT /profile/interests", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.UpdateInterests)))
	apiRouter.Handle("PUT /profile/avatar", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.UploadAvatar)))
	apiRouter.Handle("DELETE /profile/avatar", core_middlewares.Auth(authService)(http.HandlerFunc(profileTransport.DeleteAvatar)))

	// --------------------------------------------------------------------------------------------

	// ------------------------------------- ACTIVITIES -------------------------------------------

	grpcAddr := os.Getenv("RECOMMENDATION_GRPC_ADDR")
	if grpcAddr == "" {
		grpcAddr = "127.0.0.1:50051"
	}

	grpcConn, err := grpc.NewClient(grpcAddr, grpc.WithTransportCredentials(insecure.NewCredentials()))
	if err != nil {
		return fmt.Errorf("initialize chat and recommendation gRPC connection: %w", err)
	}
	defer grpcConn.Close()

	chatService := activity_chat_service.NewActivityChatService(
		activity_chat_repository.NewActivityChatRepository(pool),
		chatpb.NewChatServiceClient(grpcConn),
	)
	chatTransport := activity_chat_transport.NewHTTPActivityChatTransport(chatService, authService)
	apiRouter.Handle("GET /activities/{activity_id}/chat/messages", core_middlewares.Auth(authService)(http.HandlerFunc(chatTransport.GetHistory)))
	apiRouter.Handle("GET /activities/{activity_id}/chat/ws", core_middlewares.Auth(authService)(http.HandlerFunc(chatTransport.Connect)))

	activitiesRepo := activities_repository.NewActivitiesRepository(pool)
	recommendations := activities_service.NewRecommendationService(
		activitiesRepo,
		recommendationpb.NewRecommendationServiceClient(grpcConn),
	)
	apiRouter.Handle("GET /activities/recommended", core_middlewares.Auth(authService)(activities_transport.RecommendationsHandler(recommendations)))

	activitiesService := activities_service.NewActivitiesService(activitiesRepo, s3Client)
	statisticsCtx, stopStatistics := context.WithCancel(ctx)
	statisticsDone := make(chan struct{})
	go func() {
		defer close(statisticsDone)
		activitiesService.RunStatisticsRefresh(statisticsCtx, logger)
	}()
	defer func() {
		stopStatistics()
		<-statisticsDone
	}()
	activitesTransport := activities_transport.NewHTTPActivitiesTransport(activitiesService)

	apiRouter.Handle("GET /admin/statistics", core_middlewares.Auth(authService)(core_middlewares.RequireAdmin(http.HandlerFunc(activitesTransport.AppStatistics))))
	apiRouter.Handle("GET /admin/statistics/waitlist", core_middlewares.Auth(authService)(core_middlewares.RequireAdmin(http.HandlerFunc(activitesTransport.WaitlistStatistics))))

	apiRouter.Handle("POST /activities", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.CreateActivity)))
	apiRouter.Handle("GET /activities", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.GetActivities)))
	apiRouter.Handle("GET /activities/available", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.GetFutureActivities)))
	apiRouter.Handle("GET /activities/statistics/categories", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.RelevanceOfCategoriesByCity)))
	apiRouter.Handle("GET /activities/me", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.GetMyActivities)))
	apiRouter.Handle("GET /activities/me/statistics", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.MyStatistics)))
	apiRouter.Handle("GET /activities/{activity_id}", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.GetActivity)))
	apiRouter.Handle("GET /activities/{activity_id}/participants", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.GetParticipants)))
	apiRouter.Handle("PATCH /activities/{activity_id}", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.PatchActivity)))
	apiRouter.Handle("DELETE /activities/{activity_id}", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.DeleteActivity)))
	apiRouter.Handle("POST /activities/{activity_id}/registrations", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.JoinActivity)))
	apiRouter.Handle("DELETE /activities/{activity_id}/registrations/me", core_middlewares.Auth(authService)(http.HandlerFunc(activitesTransport.LeaveActivity)))

	// --------------------------------------------------------------------------------------------

	handler := core_middlewares.RequestID(
		core_middlewares.Logger(logger)(
			core_middlewares.Tracer(
				core_middlewares.Recover(router),
			),
		),
	)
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
