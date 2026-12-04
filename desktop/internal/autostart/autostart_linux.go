//go:build linux

package autostart

import (
	"fmt"
	"os"
	"path/filepath"
)

func SetEnabled(enabled bool) error {
	configDir, err := os.UserConfigDir()
	if err != nil {
		return err
	}
	autostartDir := filepath.Join(configDir, "autostart")
	desktopFile := filepath.Join(autostartDir, "gimmewifi.desktop")
	if !enabled {
		_ = os.Remove(desktopFile)
		return nil
	}
	exePath, err := os.Executable()
	if err != nil {
		return err
	}
	if err := os.MkdirAll(autostartDir, 0o755); err != nil {
		return err
	}
	content := fmt.Sprintf(`[Desktop Entry]
Type=Application
Name=gimmewifi
Exec=%q --background
Hidden=false
NoDisplay=false
X-GNOME-Autostart-enabled=true
`, exePath)
	return os.WriteFile(desktopFile, []byte(content), 0o644)
}
