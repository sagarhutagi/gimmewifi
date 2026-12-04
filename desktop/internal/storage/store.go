package storage

import (
	"encoding/json"
	"os"
	"path/filepath"
	"sync"
	"time"
)

const MaxActivityHistory = 100

type Account struct {
	ID                int64  `json:"id"`
	Username          string `json:"username"`
	EncryptedPassword string `json:"encryptedPassword"`
	Priority          int    `json:"priority"`
	IsEnabled         bool   `json:"isEnabled"`
	IsDefault         bool   `json:"isDefault"`
	LastSuccessAt     int64  `json:"lastSuccessAt"`
	SuccessCount      int    `json:"successCount"`
	FailureCount      int    `json:"failureCount"`
}

type ActivityEvent struct {
	ID        int64  `json:"id"`
	Title     string `json:"title"`
	Detail    string `json:"detail"`
	Success   bool   `json:"success"`
	Timestamp int64  `json:"timestamp"`
}

type Settings struct {
	AutoLogin          bool   `json:"autoLogin"`
	StartOnBoot        bool   `json:"startOnBoot"`
	NotifyConnected    bool   `json:"notifyConnected"`
	NotifyFailed       bool   `json:"notifyFailed"`
	PortalURL          string `json:"portalUrl"`
}

type StateData struct {
	NextID   int64           `json:"nextId"`
	Accounts []Account       `json:"accounts"`
	Activity []ActivityEvent `json:"activity"`
	Settings Settings        `json:"settings"`
}

type Store struct {
	mu       sync.Mutex
	path     string
	crypto   *Crypto
	data     StateData
}

func DefaultConfigDir() (string, error) {
	base, err := os.UserConfigDir()
	if err != nil {
		return "", err
	}
	return filepath.Join(base, "gimmewifi"), nil
}

func NewStore(configDir string) (*Store, error) {
	crypto, err := NewCrypto(configDir)
	if err != nil {
		return nil, err
	}
	s := &Store{
		path:   filepath.Join(configDir, "state.json"),
		crypto: crypto,
		data: StateData{
			NextID: 1,
			Settings: Settings{
				AutoLogin:       true,
				StartOnBoot:     true,
				NotifyConnected: true,
				NotifyFailed:    true,
				PortalURL:       "https://rr.pes.edu:8090/",
			},
		},
	}
	if raw, err := os.ReadFile(s.path); err == nil {
		_ = json.Unmarshal(raw, &s.data)
		if s.data.Settings.PortalURL == "" {
			s.data.Settings.PortalURL = "https://rr.pes.edu:8090/"
		}
		if s.data.NextID < 1 {
			s.data.NextID = 1
		}
	}
	_ = s.saveLocked()
	return s, nil
}

func (s *Store) saveLocked() error {
	raw, err := json.MarshalIndent(s.data, "", "  ")
	if err != nil {
		return err
	}
	return os.WriteFile(s.path, raw, 0o600)
}

func (s *Store) Snapshot() StateData {
	s.mu.Lock()
	defer s.mu.Unlock()
	cp := s.data
	cp.Accounts = append([]Account(nil), s.data.Accounts...)
	cp.Activity = append([]ActivityEvent(nil), s.data.Activity...)
	return cp
}

func (s *Store) AddAccount(username, password string) (Account, error) {
	s.mu.Lock()
	defer s.mu.Unlock()
	enc, err := s.crypto.Encrypt(password)
	if err != nil {
		return Account{}, err
	}
	id := s.data.NextID
	s.data.NextID++
	isFirst := len(s.data.Accounts) == 0
	acc := Account{
		ID:                id,
		Username:          username,
		EncryptedPassword: enc,
		Priority:          len(s.data.Accounts) + 1,
		IsEnabled:         true,
		IsDefault:         isFirst,
	}
	s.data.Accounts = append(s.data.Accounts, acc)
	err = s.saveLocked()
	return acc, err
}

func (s *Store) UpdateAccount(id int64, username, newPassword string) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	for i := range s.data.Accounts {
		if s.data.Accounts[i].ID == id {
			s.data.Accounts[i].Username = username
			if newPassword != "" {
				enc, err := s.crypto.Encrypt(newPassword)
				if err != nil {
					return err
				}
				s.data.Accounts[i].EncryptedPassword = enc
			}
			return s.saveLocked()
		}
	}
	return nil
}

func (s *Store) DeleteAccount(id int64) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	filtered := make([]Account, 0, len(s.data.Accounts))
	wasDefault := false
	for _, a := range s.data.Accounts {
		if a.ID == id {
			wasDefault = a.IsDefault
			continue
		}
		filtered = append(filtered, a)
	}
	if wasDefault && len(filtered) > 0 {
		filtered[0].IsDefault = true
	}
	s.data.Accounts = filtered
	return s.saveLocked()
}

func (s *Store) SetAccountEnabled(id int64, enabled bool) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	for i := range s.data.Accounts {
		if s.data.Accounts[i].ID == id {
			s.data.Accounts[i].IsEnabled = enabled
			break
		}
	}
	return s.saveLocked()
}

func (s *Store) SetDefaultAccount(id int64) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	for i := range s.data.Accounts {
		s.data.Accounts[i].IsDefault = s.data.Accounts[i].ID == id
	}
	return s.saveLocked()
}

func (s *Store) DecryptPassword(acc Account) (string, error) {
	return s.crypto.Decrypt(acc.EncryptedPassword)
}

func (s *Store) RecordAccountResult(id int64, success bool) {
	s.mu.Lock()
	defer s.mu.Unlock()
	for i := range s.data.Accounts {
		if s.data.Accounts[i].ID == id {
			if success {
				s.data.Accounts[i].SuccessCount++
				s.data.Accounts[i].LastSuccessAt = time.Now().UnixMilli()
			} else {
				s.data.Accounts[i].FailureCount++
			}
			break
		}
	}
	_ = s.saveLocked()
}

func (s *Store) LogActivity(title, detail string, success bool) {
	s.mu.Lock()
	defer s.mu.Unlock()
	id := s.data.NextID
	s.data.NextID++
	evt := ActivityEvent{
		ID:        id,
		Title:     title,
		Detail:    detail,
		Success:   success,
		Timestamp: time.Now().UnixMilli(),
	}
	s.data.Activity = append([]ActivityEvent{evt}, s.data.Activity...)
	if len(s.data.Activity) > MaxActivityHistory {
		s.data.Activity = s.data.Activity[:MaxActivityHistory]
	}
	_ = s.saveLocked()
}

func (s *Store) ClearActivity() error {
	s.mu.Lock()
	defer s.mu.Unlock()
	s.data.Activity = nil
	return s.saveLocked()
}

func (s *Store) UpdateSettings(fn func(*Settings)) error {
	s.mu.Lock()
	defer s.mu.Unlock()
	fn(&s.data.Settings)
	return s.saveLocked()
}
