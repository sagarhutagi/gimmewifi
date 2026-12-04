package server

import (
	"encoding/json"
	"net/http"
	"strconv"

	"gimmewifi/internal/autostart"
	"gimmewifi/internal/engine"
	"gimmewifi/internal/storage"
)

type Server struct {
	store   *storage.Store
	manager *engine.Manager
	uiHTML  []byte
}

func New(store *storage.Store, manager *engine.Manager, uiHTML []byte) *Server {
	return &Server{store: store, manager: manager, uiHTML: uiHTML}
}

func (s *Server) Handler() http.Handler {
	mux := http.NewServeMux()

	mux.HandleFunc("/", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "text/html; charset=utf-8")
		_, _ = w.Write(s.uiHTML)
	})

	mux.HandleFunc("/api/state", func(w http.ResponseWriter, r *http.Request) {
		snap := s.store.Snapshot()
		// Never return encrypted passwords in JSON API
		for i := range snap.Accounts {
			snap.Accounts[i].EncryptedPassword = ""
		}
		writeJSON(w, map[string]any{
			"runtime": s.manager.State(),
			"data":    snap,
		})
	})

	mux.HandleFunc("/api/connect", func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			go s.manager.ConnectNow()
		}
		writeJSON(w, map[string]string{"status": "ok"})
	})

	mux.HandleFunc("/api/disconnect", func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			go s.manager.DisconnectNow()
		}
		writeJSON(w, map[string]string{"status": "ok"})
	})

	mux.HandleFunc("/api/accounts", func(w http.ResponseWriter, r *http.Request) {
		switch r.Method {
		case http.MethodPost:
			var body struct {
				Username string `json:"username"`
				Password string `json:"password"`
			}
			if err := json.NewDecoder(r.Body).Decode(&body); err != nil {
				http.Error(w, err.Error(), http.StatusBadRequest)
				return
			}
			if _, err := s.store.AddAccount(body.Username, body.Password); err != nil {
				http.Error(w, err.Error(), http.StatusBadRequest)
				return
			}
			writeJSON(w, map[string]string{"status": "ok"})
		case http.MethodDelete:
			id, _ := strconv.ParseInt(r.URL.Query().Get("id"), 10, 64)
			_ = s.store.DeleteAccount(id)
			writeJSON(w, map[string]string{"status": "ok"})
		}
	})

	mux.HandleFunc("/api/accounts/default", func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			id, _ := strconv.ParseInt(r.URL.Query().Get("id"), 10, 64)
			_ = s.store.SetDefaultAccount(id)
		}
		writeJSON(w, map[string]string{"status": "ok"})
	})

	mux.HandleFunc("/api/activity", func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodDelete {
			_ = s.store.ClearActivity()
		}
		writeJSON(w, map[string]string{"status": "ok"})
	})

	mux.HandleFunc("/api/settings", func(w http.ResponseWriter, r *http.Request) {
		if r.Method == http.MethodPost {
			var body struct {
				AutoLogin       bool `json:"autoLogin"`
				StartOnBoot     bool `json:"startOnBoot"`
				NotifyConnected bool `json:"notifyConnected"`
				NotifyFailed    bool `json:"notifyFailed"`
			}
			if err := json.NewDecoder(r.Body).Decode(&body); err == nil {
				_ = s.store.UpdateSettings(func(st *storage.Settings) {
					st.AutoLogin = body.AutoLogin
					st.StartOnBoot = body.StartOnBoot
					st.NotifyConnected = body.NotifyConnected
					st.NotifyFailed = body.NotifyFailed
				})
				_ = autostart.SetEnabled(body.StartOnBoot)
			}
		}
		writeJSON(w, map[string]string{"status": "ok"})
	})

	return mux
}

func writeJSON(w http.ResponseWriter, v any) {
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(v)
}
