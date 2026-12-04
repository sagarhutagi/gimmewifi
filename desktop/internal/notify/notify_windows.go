//go:build windows

package notify

import (
	"fmt"
	"os/exec"
	"strings"
)

func Send(title, body string) {
	safeTitle := strings.ReplaceAll(title, `'`, `''`)
	safeBody := strings.ReplaceAll(body, `'`, `''`)
	script := fmt.Sprintf(
		`Add-Type -AssemblyName System.Windows.Forms; `+
			`$n = New-Object System.Windows.Forms.NotifyIcon; `+
			`$n.Icon = [System.Drawing.SystemIcons]::Information; `+
			`$n.Visible = $true; `+
			`$n.ShowBalloonTip(4000, '%s', '%s', [System.Windows.Forms.ToolTipIcon]::Info); `+
			`Start-Sleep -Milliseconds 4200; $n.Dispose()`,
		safeTitle, safeBody,
	)
	_ = exec.Command("powershell", "-NoProfile", "-WindowStyle", "Hidden", "-Command", script).Start()
}
