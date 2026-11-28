package main

import (
	"database/sql"

	"github.com/mattn/go-sqlite3"
)

const (
	notebookWriteOptions    = "?_foreign_keys=on&_busy_timeout=5000"
	notebookReadOnlyOptions = "?mode=ro&_query_only=on"
)

func init() {
	// The Android driver uses Bionic for file operations under the app sandbox.
	sql.Register("sqlite", &sqlite3.SQLiteDriver{ConnectHook: func(conn *sqlite3.SQLiteConn) error {
		if _, err := conn.Exec("PRAGMA trusted_schema=OFF", nil); err != nil {
			return err
		}
		return conn.RegisterFunc("qsobook_fold", func(input any) string {
			value, _ := input.(string)
			return foldSearch(value)
		}, true)
	}})
}
