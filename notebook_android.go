package main

/*
#include <jni.h>

static const char *notebookJavaString(JNIEnv *env, jstring value) {
	return (*env)->GetStringUTFChars(env, value, NULL);
}

static void notebookReleaseString(JNIEnv *env, jstring value, const char *text) {
	(*env)->ReleaseStringUTFChars(env, value, text);
}
*/
import "C"

import (
	"context"
	"encoding/hex"
	"errors"
	"log"
	"net"
	"net/http"
	"path/filepath"
	"time"
)

// The only caller is the Android process. The listener stays alive for the
// process lifetime, including when Android recreates the notebook activity.
//
//export Java_io_github_erickfaria_qsobook_LocalNotebook_startServer
func Java_io_github_erickfaria_qsobook_LocalNotebook_startServer(env *C.JNIEnv, _ C.jclass, directory, timezone, secret C.jstring) C.jint {
	port, err := startAndroidNotebook(
		notebookString(env, directory),
		notebookString(env, timezone),
		notebookString(env, secret),
	)
	if err != nil {
		log.Print("QSObook: could not open the Android notebook")
		return 0
	}
	return C.jint(port)
}

func notebookString(env *C.JNIEnv, value C.jstring) string {
	text := C.notebookJavaString(env, value)
	if text == nil {
		return ""
	}
	defer C.notebookReleaseString(env, value, text)
	return C.GoString(text)
}

func startAndroidNotebook(directory, timezone, secret string) (int, error) {
	key, err := hex.DecodeString(secret)
	if err != nil || len(key) != 32 || !filepath.IsAbs(directory) {
		return 0, errors.New("invalid Android notebook configuration")
	}

	location, err := time.LoadLocation(timezone)
	if err != nil || timezone == "" {
		location = time.UTC
	}
	ctx, cancel := context.WithTimeout(context.Background(), 20*time.Second)
	defer cancel()
	store, err := openStore(ctx, filepath.Join(directory, "qsobook.db"))
	if err != nil {
		return 0, err
	}
	app, err := newApp(store, location)
	if err != nil {
		store.db.Close()
		return 0, err
	}
	listener, err := net.Listen("tcp4", "127.0.0.1:0")
	if err != nil {
		store.db.Close()
		return 0, err
	}

	authority := listener.Addr().String()
	server := newNotebookHTTPServer(authority, withNotebookSession(authority, secret, app))
	stopRadioID := app.startRadioID(context.Background())
	go func() {
		if err := server.Serve(listener); err != nil && !errors.Is(err, http.ErrServerClosed) {
			log.Print("QSObook: Android listener stopped")
		}
		stopRadioID()
		app.closeTransfers()
		store.db.Close()
	}()
	return listener.Addr().(*net.TCPAddr).Port, nil
}
