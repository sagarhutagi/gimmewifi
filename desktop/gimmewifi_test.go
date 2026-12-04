package main

import (
	"net/http"
	"net/http/httptest"
	"testing"

	"gimmewifi/internal/engine"
	"gimmewifi/internal/portal"
	"gimmewifi/internal/storage"
)

func TestStoreEncryptionAndActivityCap(t *testing.T) {
	dir := t.TempDir()
	store, err := storage.NewStore(dir)
	if err != nil {
		t.Fatalf("NewStore failed: %v", err)
	}

	acc, err := store.AddAccount("student1", "secret123")
	if err != nil {
		t.Fatalf("AddAccount failed: %v", err)
	}
	if acc.EncryptedPassword == "secret123" {
		t.Fatal("password stored in plaintext")
	}
	plain, err := store.DecryptPassword(acc)
	if err != nil || plain != "secret123" {
		t.Fatalf("DecryptPassword mismatch: %v %q", err, plain)
	}

	for i := 0; i < 125; i++ {
		store.LogActivity("Event", "Detail", true)
	}
	snap := store.Snapshot()
	if len(snap.Activity) != storage.MaxActivityHistory {
		t.Fatalf("expected %d activity rows, got %d", storage.MaxActivityHistory, len(snap.Activity))
	}
}

func TestSophosResponseParsingAndManagerFlow(t *testing.T) {
	srv := httptest.NewTLSServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		_ = r.ParseForm()
		switch r.URL.Path {
		case "/login.xml":
			if r.FormValue("username") == "good" && r.FormValue("password") == "pass" {
				_, _ = w.Write([]byte("<requestresponse><status>LIVE</status></requestresponse>"))
			} else {
				_, _ = w.Write([]byte("<requestresponse><message>Invalid user name/password</message></requestresponse>"))
			}
		case "/logout.xml":
			_, _ = w.Write([]byte("<requestresponse><status>LOGOUT</status></requestresponse>"))
		}
	}))
	defer srv.Close()

	store, err := storage.NewStore(t.TempDir())
	if err != nil {
		t.Fatal(err)
	}
	_ = store.UpdateSettings(func(s *storage.Settings) {
		s.PortalURL = srv.URL
		s.NotifyConnected = false
		s.NotifyFailed = false
	})
	_, _ = store.AddAccount("bad", "wrong")
	_, _ = store.AddAccount("good", "pass")

	mgr := engine.NewManager(store, portal.NewClient())
	mgr.ConnectNow()

	st := mgr.State()
	if st.Phase != engine.PhaseConnected || st.ActiveAccount != "good" {
		t.Fatalf("expected CONNECTED with 'good', got %+v", st)
	}

	mgr.DisconnectNow()
	st = mgr.State()
	if st.Phase != engine.PhasePortalNeeded {
		t.Fatalf("expected LOGIN_REQUIRED after disconnect, got %+v", st)
	}
}
