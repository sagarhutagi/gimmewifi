//go:build windows

package launcher

import (
	"fmt"
	"os/exec"
)

func OpenAppWindow(url string) {
	appBrowsers := []string{
		`C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe`,
		`C:\Program Files\Microsoft\Edge\Application\msedge.exe`,
		`C:\Program Files\Google\Chrome\Application\chrome.exe`,
	}
	for _, bin := range appBrowsers {
		if err := exec.Command(bin, fmt.Sprintf("--app=%s", url), "--window-size=440,760").Start(); err == nil {
			return
		}
	}
	_ = exec.Command("cmd", "/c", "start", "", url).Start()
}
