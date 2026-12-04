using System.Diagnostics;

namespace gimmewifi.Services;

public static class AutoStartAndNotify
{
    public static void SetAutoStart(bool enabled)
    {
        try
        {
            var exe = Environment.ProcessPath;
            if (string.IsNullOrWhiteSpace(exe)) return;

            if (OperatingSystem.IsLinux())
            {
                var configDir = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
                var autostartDir = Path.Combine(configDir, "autostart");
                var desktopFile = Path.Combine(autostartDir, "gimmewifi.desktop");
                if (!enabled)
                {
                    if (File.Exists(desktopFile)) File.Delete(desktopFile);
                    return;
                }
                Directory.CreateDirectory(autostartDir);
                var content = $"""
                    [Desktop Entry]
                    Type=Application
                    Name=gimmewifi
                    Exec="{exe}" --background
                    Hidden=false
                    NoDisplay=false
                    X-GNOME-Autostart-enabled=true
                    """;
                File.WriteAllText(desktopFile, content);
            }
            else if (OperatingSystem.IsWindows())
            {
                const string key = @"HKCU\Software\Microsoft\Windows\CurrentVersion\Run";
                if (!enabled)
                {
                    Process.Start(new ProcessStartInfo("reg", $"delete \"{key}\" /v gimmewifi /f")
                    {
                        CreateNoWindow = true,
                        UseShellExecute = false
                    });
                    return;
                }
                Process.Start(new ProcessStartInfo("reg", $"add \"{key}\" /v gimmewifi /t REG_SZ /d \"\\\"{exe}\\\" --background\" /f")
                {
                    CreateNoWindow = true,
                    UseShellExecute = false
                });
            }
        }
        catch { }
    }

    public static void Notify(string title, string message)
    {
        try
        {
            if (OperatingSystem.IsLinux())
            {
                Process.Start(new ProcessStartInfo("notify-send", $"-a gimmewifi \"{title}\" \"{message}\"")
                {
                    CreateNoWindow = true,
                    UseShellExecute = false
                });
            }
            else if (OperatingSystem.IsWindows())
            {
                var safeTitle = title.Replace("'", "''");
                var safeMsg = message.Replace("'", "''");
                var script =
                    $"Add-Type -AssemblyName System.Windows.Forms; " +
                    $"$n = New-Object System.Windows.Forms.NotifyIcon; " +
                    $"$n.Icon = [System.Drawing.SystemIcons]::Information; " +
                    $"$n.Visible = $true; " +
                    $"$n.ShowBalloonTip(3500, '{safeTitle}', '{safeMsg}', [System.Windows.Forms.ToolTipIcon]::Info); " +
                    $"Start-Sleep -Milliseconds 3700; $n.Dispose()";
                Process.Start(new ProcessStartInfo("powershell", $"-NoProfile -WindowStyle Hidden -Command \"{script}\"")
                {
                    CreateNoWindow = true,
                    UseShellExecute = false
                });
            }
        }
        catch { }
    }

    public static void OpenUrl(string url)
    {
        try
        {
            Process.Start(new ProcessStartInfo(url) { UseShellExecute = true });
        }
        catch { }
    }
}
