using Avalonia;
using Avalonia.Controls;
using Avalonia.Interactivity;
using Avalonia.Layout;
using Avalonia.Media;
using Avalonia.Threading;
using gimmewifi.Services;

namespace gimmewifi;

public partial class MainWindow : Window
{
    private readonly CryptoStore _store;
    private readonly ConnectionManager _manager;
    private readonly DispatcherTimer _pulseTimer;
    private double _pulseTick;
    private bool _loadingSettings;

    private static readonly IBrush PureBlack = Brush.Parse("#000000");
    private static readonly IBrush SurfaceBlack = Brush.Parse("#0A0A0A");
    private static readonly IBrush Hairline = Brush.Parse("#1F1F1F");
    private static readonly IBrush TextPrimary = Brush.Parse("#F5F5F5");
    private static readonly IBrush TextMuted = Brush.Parse("#8A8A8A");
    private static readonly IBrush Green = Brush.Parse("#22C55E");

    public MainWindow(CryptoStore store, ConnectionManager manager)
    {
        InitializeComponent();
        _store = store;
        _manager = manager;

        _manager.StatusChanged += status => Dispatcher.UIThread.Post(() => RenderStatus(status));

        _pulseTimer = new DispatcherTimer { Interval = TimeSpan.FromMilliseconds(33) };
        _pulseTimer.Tick += (_, _) => AnimatePulse();

        Closing += (_, e) =>
        {
            // Keep running silently in background tray when user closes the window
            e.Cancel = true;
            Hide();
        };

        RenderStatus(_manager.CurrentStatus);
        RefreshAccounts();
        RefreshActivity();
    }

    private void AnimatePulse()
    {
        _pulseTick = (_pulseTick + 0.045) % 1.0;
        var scale = 1.0 + 0.18 * _pulseTick;
        PulseRing.RenderTransform = new ScaleTransform(scale, scale);
        PulseRing.Opacity = Math.Max(0, 0.6 * (1.0 - _pulseTick));

        var btnScale = 1.0 + 0.04 * Math.Sin(_pulseTick * Math.PI * 2);
        MainCircleBtn.RenderTransform = new ScaleTransform(btnScale, btnScale);
    }

    private void RenderStatus(RuntimeStatus status)
    {
        var isBusy = status.Phase is ConnectionPhase.Connecting or ConnectionPhase.Disconnecting;
        var isConn = status.Phase == ConnectionPhase.Connected;
        var isOff = status.Phase == ConnectionPhase.Disconnected;

        if (isBusy)
        {
            if (!_pulseTimer.IsEnabled) _pulseTimer.Start();
        }
        else
        {
            _pulseTimer.Stop();
            PulseRing.Opacity = 0;
            MainCircleBtn.RenderTransform = new ScaleTransform(1, 1);
        }

        MainCircleBtn.Background = isConn ? Green : SurfaceBlack;
        MainCircleBtn.BorderBrush = (isOff && !isBusy) ? Hairline : Green;
        MainBtnTitle.Foreground = isConn ? PureBlack : (isOff && !isBusy ? TextMuted : Green);
        MainBtnSub.Foreground = isConn ? PureBlack : TextMuted;

        MainBtnTitle.Text = status.Phase switch
        {
            ConnectionPhase.Disconnecting => "DISCONNECTING",
            ConnectionPhase.Connected => "DISCONNECT",
            ConnectionPhase.Connecting => "CONNECTING",
            ConnectionPhase.Disconnected => "NO WI-FI",
            _ => "CONNECT"
        };

        MainBtnSub.Text = status.Phase switch
        {
            ConnectionPhase.Disconnecting => "...",
            ConnectionPhase.Connected => string.IsNullOrEmpty(status.ActiveAccount) ? "CONNECTED" : status.ActiveAccount,
            ConnectionPhase.Connecting => string.IsNullOrEmpty(status.ActiveAccount) ? "..." : status.ActiveAccount,
            ConnectionPhase.AuthFailed => "FAILED",
            _ => ""
        };

        RefreshAccounts();
        RefreshActivity();
    }

    private void RefreshAccounts()
    {
        var snap = _store.Snapshot();
        AccountsListPanel.Children.Clear();
        if (snap.Accounts.Count == 0)
        {
            AccountsListPanel.Children.Add(new Border
            {
                Background = SurfaceBlack,
                BorderBrush = Hairline,
                BorderThickness = new Thickness(1),
                Padding = new Thickness(14),
                Child = new TextBlock { Text = "No accounts added yet.", Foreground = TextMuted }
            });
            return;
        }

        foreach (var acc in snap.Accounts)
        {
            var row = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto,Auto") };
            var info = new StackPanel { Spacing = 2 };
            info.Children.Add(new TextBlock
            {
                Text = acc.IsDefault ? $"{acc.Username}  [DEFAULT]" : acc.Username,
                FontWeight = FontWeight.SemiBold,
                Foreground = acc.IsDefault ? Green : TextPrimary
            });
            info.Children.Add(new TextBlock
            {
                Text = $"OK: {acc.SuccessCount} • Fail: {acc.FailureCount}",
                FontSize = 11,
                Foreground = TextMuted
            });
            row.Children.Add(info);

            var defBtn = new Button
            {
                Content = "Default",
                Background = Brushes.Transparent,
                BorderBrush = Hairline,
                BorderThickness = new Thickness(1),
                Foreground = TextPrimary,
                Margin = new Thickness(6, 0),
                Padding = new Thickness(10, 5)
            };
            defBtn.Click += (_, _) => { _store.SetDefaultAccount(acc.Id); RefreshAccounts(); };
            Grid.SetColumn(defBtn, 1);
            row.Children.Add(defBtn);

            var delBtn = new Button
            {
                Content = "Delete",
                Background = Brushes.Transparent,
                BorderBrush = Hairline,
                BorderThickness = new Thickness(1),
                Foreground = TextPrimary,
                Padding = new Thickness(10, 5)
            };
            delBtn.Click += (_, _) => { _store.DeleteAccount(acc.Id); RefreshAccounts(); };
            Grid.SetColumn(delBtn, 2);
            row.Children.Add(delBtn);

            AccountsListPanel.Children.Add(new Border
            {
                Background = SurfaceBlack,
                BorderBrush = Hairline,
                BorderThickness = new Thickness(1),
                Padding = new Thickness(14),
                Child = row
            });
        }
    }

    private void RefreshActivity()
    {
        var snap = _store.Snapshot();
        ActivityListPanel.Children.Clear();
        if (snap.Activity.Count == 0)
        {
            ActivityListPanel.Children.Add(new Border
            {
                Background = SurfaceBlack,
                BorderBrush = Hairline,
                BorderThickness = new Thickness(1),
                Padding = new Thickness(14),
                Child = new TextBlock { Text = "No activity events yet.", Foreground = TextMuted }
            });
            return;
        }

        foreach (var evt in snap.Activity)
        {
            var stack = new StackPanel { Spacing = 4 };
            var header = new Grid { ColumnDefinitions = new ColumnDefinitions("*,Auto") };
            header.Children.Add(new TextBlock
            {
                Text = evt.Title,
                FontWeight = FontWeight.SemiBold,
                Foreground = evt.Success ? Green : TextPrimary
            });
            var timeText = new TextBlock
            {
                Text = DateTimeOffset.FromUnixTimeMilliseconds(evt.Timestamp).LocalDateTime.ToString("MMM d, HH:mm"),
                FontSize = 11,
                Foreground = TextMuted
            };
            Grid.SetColumn(timeText, 1);
            header.Children.Add(timeText);
            stack.Children.Add(header);

            stack.Children.Add(new TextBlock
            {
                Text = evt.Detail,
                FontSize = 12,
                Foreground = TextMuted,
                TextWrapping = TextWrapping.Wrap
            });

            ActivityListPanel.Children.Add(new Border
            {
                Background = SurfaceBlack,
                BorderBrush = Hairline,
                BorderThickness = new Thickness(1),
                Padding = new Thickness(12),
                Child = stack
            });
        }
    }

    private void SwitchTab(int idx)
    {
        HomeTab.IsVisible = idx == 0;
        AccountsTab.IsVisible = idx == 1;
        ActivityTab.IsVisible = idx == 2;
        NavHomeBtn.Foreground = idx == 0 ? Green : TextMuted;
        NavAccountsBtn.Foreground = idx == 1 ? Green : TextMuted;
        NavActivityBtn.Foreground = idx == 2 ? Green : TextMuted;
    }

    private void OnNavHomeClick(object? s, RoutedEventArgs e) => SwitchTab(0);
    private void OnNavAccountsClick(object? s, RoutedEventArgs e) { RefreshAccounts(); SwitchTab(1); }
    private void OnNavActivityClick(object? s, RoutedEventArgs e) { RefreshActivity(); SwitchTab(2); }

    private void OnMainCircleClick(object? s, RoutedEventArgs e)
    {
        var phase = _manager.CurrentStatus.Phase;
        if (phase is ConnectionPhase.Connecting or ConnectionPhase.Disconnecting or ConnectionPhase.Disconnected) return;
        _ = Task.Run(() => phase == ConnectionPhase.Connected
            ? _manager.DisconnectNowAsync()
            : _manager.ConnectNowAsync());
    }

    private void OnShowAddAccountClick(object? s, RoutedEventArgs e)
    {
        UsernameInput.Text = "";
        PasswordInput.Text = "";
        AddAccountOverlay.IsVisible = true;
    }

    private void OnCancelAddAccountClick(object? s, RoutedEventArgs e) => AddAccountOverlay.IsVisible = false;

    private void OnSaveAccountClick(object? s, RoutedEventArgs e)
    {
        var u = UsernameInput.Text?.Trim() ?? "";
        var p = PasswordInput.Text ?? "";
        if (string.IsNullOrEmpty(u) || string.IsNullOrEmpty(p)) return;
        _store.AddAccount(u, p);
        AddAccountOverlay.IsVisible = false;
        RefreshAccounts();
    }

    private void OnClearActivityClick(object? s, RoutedEventArgs e)
    {
        _store.ClearActivity();
        RefreshActivity();
    }

    private void OnOpenSettingsClick(object? s, RoutedEventArgs e)
    {
        _loadingSettings = true;
        var st = _store.Snapshot().Settings;
        AutoLoginSwitch.IsChecked = st.AutoLogin;
        StartOnBootSwitch.IsChecked = st.StartOnBoot;
        NotifyConnectedSwitch.IsChecked = st.NotifyConnected;
        NotifyFailedSwitch.IsChecked = st.NotifyFailed;
        _loadingSettings = false;
        SettingsOverlay.IsVisible = true;
    }

    private void OnCloseSettingsClick(object? s, RoutedEventArgs e) => SettingsOverlay.IsVisible = false;

    private void OnSettingsChanged(object? s, RoutedEventArgs e)
    {
        if (_loadingSettings) return;
        var auto = AutoLoginSwitch.IsChecked == true;
        var boot = StartOnBootSwitch.IsChecked == true;
        var ok = NotifyConnectedSwitch.IsChecked == true;
        var fail = NotifyFailedSwitch.IsChecked == true;
        _store.UpdateSettings(cfg =>
        {
            cfg.AutoLogin = auto;
            cfg.StartOnBoot = boot;
            cfg.NotifyConnected = ok;
            cfg.NotifyFailed = fail;
        });
        AutoStartAndNotify.SetAutoStart(boot);
    }

    private void OnGitHubClick(object? s, RoutedEventArgs e) =>
        AutoStartAndNotify.OpenUrl("https://github.com/sagarhutagi");

    private void OnLinkedInClick(object? s, RoutedEventArgs e) =>
        AutoStartAndNotify.OpenUrl("https://www.linkedin.com/in/sagarhutagi/");
}
