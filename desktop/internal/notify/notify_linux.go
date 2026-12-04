//go:build linux

package notify

import "os/exec"

func Send(title, body string) {
	if path, err := exec.LookPath("notify-send"); err == nil {
		_ = exec.Command(path, "-a", "gimmewifi", title, body).Start()
	}
}
