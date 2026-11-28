package main

import (
	"crypto/subtle"
	"net/http"
)

func withNotebookSession(authority, secret string, app http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		cookie, err := r.Cookie("qsobook-session")
		if r.Host != authority || err != nil || subtle.ConstantTimeCompare([]byte(cookie.Value), []byte(secret)) != 1 {
			http.Error(w, "Forbidden", http.StatusForbidden)
			return
		}
		app.ServeHTTP(w, r)
	})
}
