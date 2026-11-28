package main

import (
	"context"
	"net/http"
	"net/http/httptest"
	"net/url"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

func TestNotebookSessionWrapsTheSharedHTTPApplication(t *testing.T) {
	const authority = "127.0.0.1:35325"
	const secret = "synthetic-session-key"
	store, err := openStore(context.Background(), filepath.Join(t.TempDir(), "notebook.db"))
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { store.db.Close() })
	app, err := newApp(store, time.UTC)
	if err != nil {
		t.Fatal(err)
	}
	handler := withNotebookSession(authority, secret, app)
	for _, tc := range []struct {
		name, host, cookie string
		want               int
	}{
		{"session is required", authority, "", http.StatusForbidden},
		{"incorrect session", authority, "incorrect", http.StatusForbidden},
		{"wrong loopback port", "127.0.0.1:35326", secret, http.StatusForbidden},
		{"valid session", authority, secret, http.StatusOK},
	} {
		t.Run(tc.name, func(t *testing.T) {
			req := httptest.NewRequest("GET", "http://"+tc.host+"/", nil)
			if tc.cookie != "" {
				req.AddCookie(&http.Cookie{Name: "qsobook-session", Value: tc.cookie})
			}
			w := httptest.NewRecorder()
			handler.ServeHTTP(w, req)
			if w.Code != tc.want {
				t.Fatalf("status %d, want %d", w.Code, tc.want)
			}
			if tc.want == http.StatusOK && !strings.Contains(w.Body.String(), `href="/privacy"`) {
				t.Fatal("privacy link missing from the notebook")
			}
		})
	}
	form := url.Values{"csrf": {"invalid"}}
	req := httptest.NewRequest("POST", "http://"+authority+"/round/start", strings.NewReader(form.Encode()))
	req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	req.AddCookie(&http.Cookie{Name: "qsobook-session", Value: secret})
	w := httptest.NewRecorder()
	handler.ServeHTTP(w, req)
	if w.Code != http.StatusForbidden {
		t.Fatalf("an authenticated POST still needs CSRF validation, got %d", w.Code)
	}
}
