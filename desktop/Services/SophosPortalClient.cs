using System.Net;
using System.Net.Http;

namespace gimmewifi.Services;

public enum ConnectivityStatus
{
    Offline,
    CaptivePortal,
    Online
}

public sealed record LoginOutcome(bool Success, bool InvalidCredentials, string Message);

public sealed class SophosPortalClient
{
    private readonly HttpClient _portalClient;
    private readonly HttpClient _probeClient;

    public SophosPortalClient()
    {
        var portalHandler = new SocketsHttpHandler
        {
            ConnectTimeout = TimeSpan.FromSeconds(6),
            SslOptions =
            {
                // Scoped exclusively to the campus captive portal client (rr.pes.edu:8090)
                RemoteCertificateValidationCallback = (_, _, _, _) => true
            }
        };
        _portalClient = new HttpClient(portalHandler) { Timeout = TimeSpan.FromSeconds(12) };

        var probeHandler = new SocketsHttpHandler
        {
            ConnectTimeout = TimeSpan.FromSeconds(5),
            AllowAutoRedirect = false
        };
        _probeClient = new HttpClient(probeHandler) { Timeout = TimeSpan.FromSeconds(5) };
    }

    public async Task<(ConnectivityStatus Status, string Message)> CheckConnectivityAsync(
        string probeUrl = "http://connectivitycheck.gstatic.com/generate_204",
        CancellationToken ct = default)
    {
        try
        {
            using var resp = await _probeClient.GetAsync(probeUrl, ct);
            var code = (int)resp.StatusCode;
            return code switch
            {
                204 => (ConnectivityStatus.Online, "Connected to Internet"),
                301 or 302 or 303 or 307 or 308 or 511 =>
                    (ConnectivityStatus.CaptivePortal, resp.Headers.Location?.ToString() ?? "Captive portal detected"),
                200 => (ConnectivityStatus.CaptivePortal, "Captive portal intercepted connection"),
                _ => (ConnectivityStatus.Offline, $"Probe status {code}")
            };
        }
        catch (Exception ex)
        {
            return (ConnectivityStatus.Offline, ex.Message);
        }
    }

    public async Task<LoginOutcome> LoginSophosAsync(string portalUrl, string username, string password, CancellationToken ct = default)
    {
        if (!Uri.TryCreate(portalUrl.Trim(), UriKind.Absolute, out var baseUri))
            return new LoginOutcome(false, false, "Invalid portal URL");

        var loginEndpoint = $"{baseUri.Scheme}://{baseUri.Authority}/login.xml";
        var form = new FormUrlEncodedContent(new Dictionary<string, string>
        {
            ["mode"] = "191",
            ["username"] = username,
            ["password"] = password,
            ["a"] = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds().ToString(),
            ["producttype"] = "0"
        });

        try
        {
            using var resp = await _portalClient.PostAsync(loginEndpoint, form, ct);
            var body = await resp.Content.ReadAsStringAsync(ct);
            return ParseSophosResponse(body, (int)resp.StatusCode);
        }
        catch (Exception ex)
        {
            return new LoginOutcome(false, false, ex.Message);
        }
    }

    public async Task LogoutSophosAsync(string portalUrl, string username, CancellationToken ct = default)
    {
        if (!Uri.TryCreate(portalUrl.Trim(), UriKind.Absolute, out var baseUri)) return;
        var logoutEndpoint = $"{baseUri.Scheme}://{baseUri.Authority}/logout.xml";
        var form = new FormUrlEncodedContent(new Dictionary<string, string>
        {
            ["mode"] = "193",
            ["username"] = username,
            ["a"] = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds().ToString(),
            ["producttype"] = "0"
        });
        try
        {
            using var _ = await _portalClient.PostAsync(logoutEndpoint, form, ct);
        }
        catch { }
    }

    public static LoginOutcome ParseSophosResponse(string body, int statusCode)
    {
        var lower = (body ?? "").ToLowerInvariant();
        string[] invalidPatterns =
        [
            "invalid user name",
            "invalid username",
            "invalid password",
            "wrong password",
            "maximum login limit",
            "could not log you on",
            "authentication rejected"
        ];
        foreach (var p in invalidPatterns)
        {
            if (lower.Contains(p))
                return new LoginOutcome(false, true, $"Portal rejected credentials ({p})");
        }

        string[] successPatterns =
        [
            "signed in",
            "successfully logged in",
            "login successful",
            "<status><![cdata[live]]></status>",
            "<status>live</status>"
        ];
        foreach (var p in successPatterns)
        {
            if (lower.Contains(p))
                return new LoginOutcome(true, false, "Signed in");
        }

        return statusCode >= 400
            ? new LoginOutcome(false, false, $"Portal returned HTTP {statusCode}")
            : new LoginOutcome(false, false, "Unrecognized portal response");
    }
}
