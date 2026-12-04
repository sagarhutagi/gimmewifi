using Avalonia;

namespace gimmewifi;

internal static class Program
{
    public static bool StartInBackground { get; private set; }

    [STAThread]
    public static void Main(string[] args)
    {
        StartInBackground = args.Contains("--background", StringComparer.OrdinalIgnoreCase);
        BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
    }

    public static AppBuilder BuildAvaloniaApp()
        => AppBuilder.Configure<App>()
            .UsePlatformDetect()
            .LogToTrace();
}
