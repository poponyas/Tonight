package core_email

import (
	"bufio"
	"fmt"
	"net"
	"strings"
	"testing"
	"time"
)

func TestSMTPConfigTLSMode(t *testing.T) {
	t.Setenv("SMTP_HOST", "smtp.example.com")
	t.Setenv("SMTP_PORT", "2525")
	t.Setenv("SMTP_USER", "test-user")
	t.Setenv("SMTP_PASSWORD", "test-password")
	t.Setenv("SMTP_FROM", "test@example.com")

	for _, mode := range []string{"ssl", "starttls", "none", "opportunistic"} {
		t.Run(mode, func(t *testing.T) {
			t.Setenv("SMTP_TLS_MODE", mode)
			cfg, err := NewConfig()
			if mode == "none" || mode == "opportunistic" {
				if err == nil {
					t.Fatal("insecure or unknown TLS mode must be rejected")
				}
				return
			}
			if err != nil {
				t.Fatal(err)
			}
			if cfg.TLSMode != mode || cfg.Port != 2525 {
				t.Fatalf("unexpected SMTP configuration: mode=%q port=%d", cfg.TLSMode, cfg.Port)
			}
		})
	}
}

func TestSTARTTLSRejectsServerWithoutTLSBeforeAuthentication(t *testing.T) {
	listener, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = listener.Close() })
	result := make(chan error, 1)
	go func() {
		conn, err := listener.Accept()
		if err != nil {
			result <- err
			return
		}
		defer conn.Close()
		if err := conn.SetDeadline(time.Now().Add(5 * time.Second)); err != nil {
			result <- err
			return
		}
		if _, err := fmt.Fprint(conn, "220 localhost ESMTP ready\r\n"); err != nil {
			result <- err
			return
		}
		reader := bufio.NewReader(conn)
		line, err := reader.ReadString('\n')
		if err != nil || !strings.HasPrefix(line, "EHLO ") {
			result <- fmt.Errorf("expected EHLO, got %q: %v", line, err)
			return
		}
		if _, err := fmt.Fprint(conn, "250-localhost\r\n250 AUTH PLAIN\r\n"); err != nil {
			result <- err
			return
		}
		line, err = reader.ReadString('\n')
		if err == nil || line != "" {
			result <- fmt.Errorf("client sent a command without TLS: %q", line)
			return
		}
		if timeout, ok := err.(net.Error); ok && timeout.Timeout() {
			result <- fmt.Errorf("client did not close the insecure connection")
			return
		}
		result <- nil
	}()

	sender, err := NewSender(Config{
		Host: "127.0.0.1", Port: listener.Addr().(*net.TCPAddr).Port,
		TLSMode: "starttls", Username: "test-user", Password: "test-password",
		From: "test@example.com",
	})
	if err != nil {
		t.Fatal(err)
	}
	err = sender.client.DialWithContext(t.Context())
	if err == nil {
		_ = sender.client.Close()
		t.Fatal("connection to SMTP server without STARTTLS must fail")
	}
	if !strings.Contains(err.Error(), "does not support STARTTLS") {
		t.Fatalf("unexpected SMTP error: %v", err)
	}
	select {
	case err := <-result:
		if err != nil {
			t.Fatal(err)
		}
	case <-time.After(6 * time.Second):
		t.Fatal("SMTP server did not finish")
	}
}
