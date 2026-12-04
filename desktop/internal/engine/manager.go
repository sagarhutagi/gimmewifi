package engine

import (
	"sort"
	"sync"
	"time"

	"gimmewifi/internal/notify"
	"gimmewifi/internal/portal"
	"gimmewifi/internal/storage"
)

type Phase string

const (
	PhaseDisconnected  Phase = "DISCONNECTED"
	PhaseConnecting    Phase = "CONNECTING"
	PhaseDisconnecting Phase = "DISCONNECTING"
	PhaseConnected     Phase = "CONNECTED"
	PhasePortalNeeded  Phase = "LOGIN_REQUIRED"
	PhaseFailed        Phase = "AUTH_FAILED"
)

type RuntimeState struct {
	Phase         Phase  `json:"phase"`
	ActiveAccount string `json:"activeAccount"`
	StatusMessage string `json:"statusMessage"`
}

type Manager struct {
	mu                   sync.Mutex
	store                *storage.Store
	client               *portal.Client
	state                RuntimeState
	manuallyDisconnected bool
	activeAccountID      int64
}

func NewManager(store *storage.Store, client *portal.Client) *Manager {
	return &Manager{
		store:  store,
		client: client,
		state: RuntimeState{
			Phase:         PhaseDisconnected,
			StatusMessage: "Checking network...",
		},
	}
}

func (m *Manager) State() RuntimeState {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.state
}

func (m *Manager) StartBackgroundLoop(stopCh <-chan struct{}) {
	go func() {
		m.CheckAndMaybeConnect()
		ticker := time.NewTicker(12 * time.Second)
		defer ticker.Stop()
		for {
			select {
			case <-stopCh:
				return
			case <-ticker.C:
				m.CheckAndMaybeConnect()
			}
		}
	}()
}

func (m *Manager) CheckAndMaybeConnect() {
	m.mu.Lock()
	if m.state.Phase == PhaseConnecting || m.state.Phase == PhaseDisconnecting {
		m.mu.Unlock()
		return
	}
	m.mu.Unlock()

	status, msg := m.client.CheckConnectivity("http://connectivitycheck.gstatic.com/generate_204")
	snap := m.store.Snapshot()

	m.mu.Lock()
	switch status {
	case portal.StatusOnline:
		m.manuallyDisconnected = false
		m.state.Phase = PhaseConnected
		m.state.StatusMessage = "Connected to Internet"
		m.mu.Unlock()
	case portal.StatusOffline:
		m.manuallyDisconnected = false
		m.state.Phase = PhaseDisconnected
		m.state.ActiveAccount = ""
		m.state.StatusMessage = msg
		m.mu.Unlock()
	case portal.StatusCaptivePortal:
		shouldAuto := snap.Settings.AutoLogin && !m.manuallyDisconnected
		m.state.Phase = PhasePortalNeeded
		m.state.StatusMessage = "Captive portal detected"
		m.mu.Unlock()
		if shouldAuto {
			m.ConnectNow()
		}
	}
}

func (m *Manager) ConnectNow() {
	m.mu.Lock()
	if m.state.Phase == PhaseConnecting || m.state.Phase == PhaseDisconnecting {
		m.mu.Unlock()
		return
	}
	m.manuallyDisconnected = false
	m.state.Phase = PhaseConnecting
	m.state.StatusMessage = "Signing in..."
	m.mu.Unlock()

	snap := m.store.Snapshot()
	eligible := orderedAccounts(snap.Accounts)
	if len(eligible) == 0 {
		m.mu.Lock()
		m.state.Phase = PhaseFailed
		m.state.StatusMessage = "Add an account first"
		m.mu.Unlock()
		m.store.LogActivity("Authentication Failed", "No enabled accounts configured", false)
		return
	}

	for _, acc := range eligible {
		m.mu.Lock()
		m.state.Phase = PhaseConnecting
		m.state.ActiveAccount = acc.Username
		m.state.StatusMessage = "Signing in with " + acc.Username
		m.mu.Unlock()

		pass, err := m.store.DecryptPassword(acc)
		if err != nil {
			m.store.LogActivity("Decrypt Failed", acc.Username, false)
			continue
		}

		outcome := m.client.LoginSophos(snap.Settings.PortalURL, acc.Username, pass)
		if outcome.Success {
			m.store.RecordAccountResult(acc.ID, true)
			m.store.LogActivity("Signed In", "Connected using "+acc.Username, true)
			m.mu.Lock()
			m.activeAccountID = acc.ID
			m.state.Phase = PhaseConnected
			m.state.ActiveAccount = acc.Username
			m.state.StatusMessage = "Connected"
			m.mu.Unlock()
			if snap.Settings.NotifyConnected {
				notify.Send("gimmewifi", "Connected as "+acc.Username)
			}
			return
		}

		m.store.RecordAccountResult(acc.ID, false)
		m.store.LogActivity("Login Attempt Failed", acc.Username+": "+outcome.Message, false)
		if !outcome.InvalidCredentials {
			break
		}
	}

	m.mu.Lock()
	m.state.Phase = PhaseFailed
	m.state.StatusMessage = "Sign-in failed"
	m.mu.Unlock()
	if snap.Settings.NotifyFailed {
		notify.Send("gimmewifi", "Wi-Fi sign-in failed")
	}
}

func (m *Manager) DisconnectNow() {
	m.mu.Lock()
	if m.state.Phase == PhaseDisconnecting {
		m.mu.Unlock()
		return
	}
	user := m.state.ActiveAccount
	m.manuallyDisconnected = true
	m.state.Phase = PhaseDisconnecting
	m.state.StatusMessage = "Disconnecting..."
	m.mu.Unlock()

	snap := m.store.Snapshot()
	if user == "" && len(snap.Accounts) > 0 {
		user = snap.Accounts[0].Username
	}
	_ = m.client.LogoutSophos(snap.Settings.PortalURL, user)
	m.store.LogActivity("Disconnected", "Signed out from captive portal", true)

	m.mu.Lock()
	m.state.Phase = PhasePortalNeeded
	m.state.ActiveAccount = ""
	m.state.StatusMessage = "Disconnected"
	m.mu.Unlock()
}

func orderedAccounts(accounts []storage.Account) []storage.Account {
	enabled := make([]storage.Account, 0, len(accounts))
	for _, a := range accounts {
		if a.IsEnabled {
			enabled = append(enabled, a)
		}
	}
	sort.SliceStable(enabled, func(i, j int) bool {
		if enabled[i].IsDefault != enabled[j].IsDefault {
			return enabled[i].IsDefault
		}
		return enabled[i].Priority < enabled[j].Priority
	})
	return enabled
}
