//go:build !android

package main

import (
	"database/sql/driver"

	"modernc.org/sqlite"
)

const (
	notebookWriteOptions    = "?_pragma=foreign_keys(1)&_pragma=busy_timeout(5000)"
	notebookReadOnlyOptions = "?mode=ro&_pragma=query_only(1)&_pragma=trusted_schema(0)"
)

func init() {
	sqlite.MustRegisterDeterministicScalarFunction("qsobook_fold", 1, func(_ *sqlite.FunctionContext, args []driver.Value) (driver.Value, error) {
		value, _ := args[0].(string)
		return foldSearch(value), nil
	})
}
