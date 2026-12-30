package main

import (
	"bytes"
	"context"
	"crypto/subtle"
	"encoding/json"
	"errors"
	"flag"
	"io"
	"log"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"time"
)

type serverCfg struct {
	addr      string
	rootDir   string
	token     string
	startedAt time.Time
}

type execReq struct {
	Command    string `json:"command"`
	Cwd        string `json:"cwd"`
	TimeoutSec int    `json:"timeout_sec"`
}

type writeReq struct {
	Path    string `json:"path"`
	Content string `json:"content"`
}

func main() {
	addr := flag.String("addr", "127.0.0.1:47891", "listen address (loopback only)")
	root := flag.String("root", ".", "workspace root directory")
	token := flag.String("token", "", "bearer auth token (or AIKO_BRIDGE_TOKEN env)")
	flag.Parse()

	tok := *token
	if tok == "" {
		tok = os.Getenv("AIKO_BRIDGE_TOKEN")
	}

	absRoot, err := filepath.Abs(*root)
	if err != nil {
		log.Fatalf("resolve root: %v", err)
	}
	_ = os.MkdirAll(absRoot, 0o755)

	cfg := &serverCfg{
		addr:      *addr,
		rootDir:   absRoot,
		token:     tok,
		startedAt: time.Now(),
	}

	mux := http.NewServeMux()
	mux.HandleFunc("/health", cfg.handleHealth)
	mux.HandleFunc("/sys/info", cfg.auth(cfg.handleSysInfo))
	mux.HandleFunc("/exec", cfg.auth(cfg.handleExec))
	mux.HandleFunc("/fs/list", cfg.auth(cfg.handleFsList))
	mux.HandleFunc("/fs/read", cfg.auth(cfg.handleFsRead))
	mux.HandleFunc("/fs/write", cfg.auth(cfg.handleFsWrite))

	srv := &http.Server{
		Addr:              cfg.addr,
		Handler:           mux,
		ReadHeaderTimeout: 10 * time.Second,
	}

	log.Printf("aiko_bridge listening on %s root=%s", cfg.addr, cfg.rootDir)
	if err := srv.ListenAndServe(); err != nil && !errors.Is(err, http.ErrServerClosed) {
		log.Fatalf("listen failed: %v", err)
	}
}

func (c *serverCfg) auth(next http.HandlerFunc) http.HandlerFunc {
	return func(w http.ResponseWriter, r *http.Request) {
		if c.token != "" {
			got := strings.TrimPrefix(r.Header.Get("Authorization"), "Bearer ")
			if subtle.ConstantTimeCompare([]byte(got), []byte(c.token)) != 1 {
				writeJSON(w, http.StatusUnauthorized, map[string]any{"ok": false, "error": "unauthorized"})
				return
			}
		}
		next(w, r)
	}
}

func (c *serverCfg) handleHealth(w http.ResponseWriter, _ *http.Request) {
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":         true,
		"pid":        os.Getpid(),
		"goos":       runtime.GOOS,
		"goarch":     runtime.GOARCH,
		"uptime_sec": int64(time.Since(c.startedAt).Seconds()),
		"root":       c.rootDir,
	})
}

func (c *serverCfg) handleSysInfo(w http.ResponseWriter, _ *http.Request) {
	host, _ := os.Hostname()
	writeJSON(w, http.StatusOK, map[string]any{
		"ok":       true,
		"hostname": host,
		"os":       runtime.GOOS,
		"arch":     runtime.GOARCH,
		"cpus":     runtime.NumCPU(),
		"uid":      os.Getuid(),
		"gid":      os.Getgid(),
		"root":     c.rootDir,
	})
}

func (c *serverCfg) handleExec(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
		return
	}
	var req execReq
	if err := json.NewDecoder(io.LimitReader(r.Body, 1<<20)).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "invalid json"})
		return
	}
	if strings.TrimSpace(req.Command) == "" {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "command is required"})
		return
	}

	timeout := req.TimeoutSec
	if timeout <= 0 {
		timeout = 30
	}
	if timeout > 120 {
		timeout = 120
	}

	cwd := c.rootDir
	if req.Cwd != "" {
		resolved, err := c.safePath(req.Cwd)
		if err != nil {
			writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
			return
		}
		cwd = resolved
	}

	shell := "/system/bin/sh"
	if _, err := os.Stat(shell); err != nil {
		shell = "/bin/sh"
	}

	ctx, cancel := context.WithTimeout(r.Context(), time.Duration(timeout)*time.Second)
	defer cancel()

	start := time.Now()
	cmd := exec.CommandContext(ctx, shell, "-c", req.Command)
	cmd.Dir = cwd
	var stdout, stderr bytes.Buffer
	cmd.Stdout = &stdout
	cmd.Stderr = &stderr

	err := cmd.Run()
	exitCode := 0
	if err != nil {
		var exitErr *exec.ExitError
		if errors.As(err, &exitErr) {
			exitCode = exitErr.ExitCode()
		} else {
			exitCode = -1
		}
	}

	writeJSON(w, http.StatusOK, map[string]any{
		"ok":          exitCode == 0,
		"exit_code":   exitCode,
		"stdout":      truncateStr(stdout.String(), 65536),
		"stderr":      truncateStr(stderr.String(), 32768),
		"duration_ms": time.Since(start).Milliseconds(),
	})
}

func (c *serverCfg) handleFsList(w http.ResponseWriter, r *http.Request) {
	rel := r.URL.Query().Get("path")
	target, err := c.safePath(rel)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	entries, err := os.ReadDir(target)
	if err != nil {
		writeJSON(w, http.StatusNotFound, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	out := make([]map[string]any, 0, len(entries))
	for _, e := range entries {
		info, _ := e.Info()
		size := int64(0)
		if info != nil {
			size = info.Size()
		}
		out = append(out, map[string]any{
			"name":   e.Name(),
			"is_dir": e.IsDir(),
			"size":   size,
		})
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "path": target, "entries": out})
}

func (c *serverCfg) handleFsRead(w http.ResponseWriter, r *http.Request) {
	rel := r.URL.Query().Get("path")
	target, err := c.safePath(rel)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	f, err := os.Open(target)
	if err != nil {
		writeJSON(w, http.StatusNotFound, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	defer f.Close()

	data, err := io.ReadAll(io.LimitReader(f, 512*1024))
	if err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "path": target, "content": string(data)})
}

func (c *serverCfg) handleFsWrite(w http.ResponseWriter, r *http.Request) {
	if r.Method != http.MethodPost {
		writeJSON(w, http.StatusMethodNotAllowed, map[string]any{"ok": false, "error": "POST required"})
		return
	}
	var req writeReq
	if err := json.NewDecoder(io.LimitReader(r.Body, 2<<20)).Decode(&req); err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": "invalid json"})
		return
	}
	target, err := c.safePath(req.Path)
	if err != nil {
		writeJSON(w, http.StatusBadRequest, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	if err := os.MkdirAll(filepath.Dir(target), 0o755); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	if err := os.WriteFile(target, []byte(req.Content), 0o644); err != nil {
		writeJSON(w, http.StatusInternalServerError, map[string]any{"ok": false, "error": err.Error()})
		return
	}
	writeJSON(w, http.StatusOK, map[string]any{"ok": true, "path": target, "bytes": len(req.Content)})
}

func (c *serverCfg) safePath(rel string) (string, error) {
	if rel == "" || rel == "." {
		return c.rootDir, nil
	}
	var joined string
	if filepath.IsAbs(rel) {
		joined = filepath.Clean(rel)
	} else {
		joined = filepath.Clean(filepath.Join(c.rootDir, rel))
	}
	if joined != c.rootDir && !strings.HasPrefix(joined, c.rootDir+string(os.PathSeparator)) {
		return "", errors.New("path escapes workspace root")
	}
	return joined, nil
}

func truncateStr(s string, max int) string {
	if len(s) <= max {
		return s
	}
	return s[:max] + "\n...[truncated]"
}

func writeJSON(w http.ResponseWriter, code int, v any) {
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(code)
	_ = json.NewEncoder(w).Encode(v)
}
