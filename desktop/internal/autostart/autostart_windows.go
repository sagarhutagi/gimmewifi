//go:build windows

package autostart

import (
	"fmt"
	"os"
	"os/exec"
)

const runKey = `HKCU\Software\Microsoft\Windows\CurrentVersion\Run`

func SetEnabled(enabled bool) error {
	if !enabled {
		_ = exec.Command("reg", "delete", runKey, "/v", "gimmewifi", "/f").Run()
		return nil
	}
	exePath, err := os.Executable()
	if err != nil {
		return err
	}
	val := fmt.Sprintf(`"%s" --background`, exePath)
	return exec.Command("reg", "add", runKey, "/v", "gimmewifi", "/t", "REG_SZ", "/d", val, "/f").Run()
}
