//go:build linux

package launcher

import (
	"fmt"
	"os/exec"
)

func OpenAppWindow(url string) {
	appBrowsers := []string{"google-chrome", "chromium", "chromium-browser", "brave-browser", "microsoft-edge"}
	for _, bin := range appBrowsers {
		if path, err := exec.LookPath(bin); err == nil {
			_ = exec.Command(path, fmt.Sprintf("--app=%s", url), "--window-size=440,760").Start()
			return
		}
	}
	if path, err := exec.LookPath("xdg-open"); err == nil {
		_ = exec.Command(path, url).Start()
	}
}
