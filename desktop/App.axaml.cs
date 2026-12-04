using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Markup.Xaml;
using Avalonia.Media.Imaging;
using Avalonia.Platform;
using gimmewifi.Services;

namespace gimmewifi;

public sealed class App : Application
{
    private readonly CancellationTokenSource _cts = new();
    private CryptoStore? _store;
    private ConnectionManager? _manager;
    private MainWindow? _mainWindow;
    private TrayIcon? _trayIcon;

    public override void Initialize()
    {
        AvaloniaXamlLoader.Load(this);
    }

    public override void OnFrameworkInitializationCompleted()
    {
        if (ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop)
        {
            desktop.ShutdownMode = ShutdownMode.OnExplicitShutdown;

            _store = new CryptoStore();
            var client = new SophosPortalClient();
            _manager = new ConnectionManager(_store, client);

            var snap = _store.Snapshot();
            AutoStartAndNotify.SetAutoStart(snap.Settings.StartOnBoot);

            _mainWindow = new MainWindow(_store, _manager);
            _mainWindow.Icon = CreateMinimalIcon();

            SetupTrayIcon(desktop);

            _ = Task.Run(() => _manager.StartLoopAsync(_cts.Token));

            if (!Program.StartInBackground)
            {
                desktop.MainWindow = _mainWindow;
                _mainWindow.Show();
            }
        }
        base.OnFrameworkInitializationCompleted();
    }

    private void SetupTrayIcon(IClassicDesktopStyleApplicationLifetime desktop)
    {
        var openItem = new NativeMenuItem("Open gimmewifi");
        openItem.Click += (_, _) => ShowMainWindow();

        var connectItem = new NativeMenuItem("Connect Now");
        connectItem.Click += (_, _) => _ = Task.Run(() => _manager?.ConnectNowAsync(_cts.Token));

        var disconnectItem = new NativeMenuItem("Disconnect");
        disconnectItem.Click += (_, _) => _ = Task.Run(() => _manager?.DisconnectNowAsync(_cts.Token));

        var exitItem = new NativeMenuItem("Exit");
        exitItem.Click += (_, _) =>
        {
            _cts.Cancel();
            _trayIcon?.Dispose();
            desktop.Shutdown();
        };

        var menu = new NativeMenu();
        menu.Items.Add(openItem);
        menu.Items.Add(new NativeMenuItemSeparator());
        menu.Items.Add(connectItem);
        menu.Items.Add(disconnectItem);
        menu.Items.Add(new NativeMenuItemSeparator());
        menu.Items.Add(exitItem);

        _trayIcon = new TrayIcon
        {
            Icon = CreateMinimalIcon(),
            ToolTipText = "gimmewifi",
            Menu = menu,
            IsVisible = true
        };
        _trayIcon.Clicked += (_, _) => ShowMainWindow();
    }

    private void ShowMainWindow()
    {
        if (_mainWindow == null) return;
        _mainWindow.Show();
        _mainWindow.WindowState = WindowState.Normal;
        _mainWindow.Activate();
    }

    private static WindowIcon CreateMinimalIcon()
    {
        const int size = 32;
        var bmp = new WriteableBitmap(
            new PixelSize(size, size),
            new Vector(96, 96),
            PixelFormat.Bgra8888,
            AlphaFormat.Premul);

        using (var fb = bmp.Lock())
        {
            var pixels = new int[size * size];
            for (int y = 0; y < size; y++)
            {
                for (int x = 0; x < size; x++)
                {
                    bool border = (x >= 4 && x <= 27 && (y == 4 || y == 5 || y == 26 || y == 27)) ||
                                  (y >= 4 && y <= 27 && (x == 4 || x == 5 || x == 26 || x == 27));
                    int dx = x - 16, dy = y - 16;
                    bool dot = dx * dx + dy * dy <= 20;
                    // BGRA: green #22C55E -> unchecked((int)0xFF22C55E)
                    pixels[y * size + x] = (border || dot) ? unchecked((int)0xFF22C55Eu) : unchecked((int)0xFF000000u);
                }
            }
            System.Runtime.InteropServices.Marshal.Copy(pixels, 0, fb.Address, pixels.Length);
        }
        return new WindowIcon(bmp);
    }
}
