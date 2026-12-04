namespace gimmewifi.Services;

public enum ConnectionPhase
{
    Disconnected,
    Connecting,
    Disconnecting,
    Connected,
    LoginRequired,
    AuthFailed
}

public sealed record RuntimeStatus(
    ConnectionPhase Phase,
    string ActiveAccount,
    string StatusMessage
);

public sealed class ConnectionManager
{
    private readonly CryptoStore _store;
    private readonly SophosPortalClient _client;
    private readonly SemaphoreSlim _opLock = new(1, 1);
    private volatile bool _manuallyDisconnected;
    private RuntimeStatus _status = new(ConnectionPhase.Disconnected, "", "Checking network...");

    public event Action<RuntimeStatus>? StatusChanged;

    public ConnectionManager(CryptoStore store, SophosPortalClient client)
    {
        _store = store;
        _client = client;
    }

    public RuntimeStatus CurrentStatus => _status;

    private void SetStatus(ConnectionPhase phase, string account, string message)
    {
        _status = new RuntimeStatus(phase, account, message);
        StatusChanged?.Invoke(_status);
    }

    public async Task StartLoopAsync(CancellationToken ct)
    {
        while (!ct.IsCancellationRequested)
        {
            await CheckAndMaybeConnectAsync(ct);
            try
            {
                await Task.Delay(TimeSpan.FromSeconds(12), ct);
            }
            catch (OperationCanceledException)
            {
                break;
            }
        }
    }

    public async Task CheckAndMaybeConnectAsync(CancellationToken ct = default)
    {
        if (_status.Phase is ConnectionPhase.Connecting or ConnectionPhase.Disconnecting) return;

        var (netStatus, msg) = await _client.CheckConnectivityAsync(ct: ct);
        var snap = _store.Snapshot();

        switch (netStatus)
        {
            case ConnectivityStatus.Online:
                _manuallyDisconnected = false;
                SetStatus(ConnectionPhase.Connected, _status.ActiveAccount, "Connected");
                break;
            case ConnectivityStatus.Offline:
                _manuallyDisconnected = false;
                SetStatus(ConnectionPhase.Disconnected, "", msg);
                break;
            case ConnectivityStatus.CaptivePortal:
                SetStatus(ConnectionPhase.LoginRequired, "", "Captive portal detected");
                if (snap.Settings.AutoLogin && !_manuallyDisconnected)
                    await ConnectNowAsync(ct);
                break;
        }
    }

    public async Task ConnectNowAsync(CancellationToken ct = default)
    {
        if (!await _opLock.WaitAsync(0, ct)) return;
        try
        {
            _manuallyDisconnected = false;
            SetStatus(ConnectionPhase.Connecting, "", "Signing in...");

            var snap = _store.Snapshot();
            var eligible = snap.Accounts
                .Where(a => a.IsEnabled)
                .OrderByDescending(a => a.IsDefault)
                .ThenBy(a => a.Priority)
                .ToList();

            if (eligible.Count == 0)
            {
                _store.LogActivity("Authentication Failed", "No accounts configured", false);
                SetStatus(ConnectionPhase.AuthFailed, "", "Add an account first");
                return;
            }

            foreach (var acc in eligible)
            {
                SetStatus(ConnectionPhase.Connecting, acc.Username, $"Signing in with {acc.Username}");
                string password;
                try
                {
                    password = _store.Decrypt(acc.EncryptedPassword);
                }
                catch
                {
                    _store.LogActivity("Decrypt Failed", acc.Username, false);
                    continue;
                }

                var outcome = await _client.LoginSophosAsync(snap.Settings.PortalUrl, acc.Username, password, ct);
                if (outcome.Success)
                {
                    _store.RecordAccountResult(acc.Id, true);
                    _store.LogActivity("Signed In", $"Connected using {acc.Username}", true);
                    SetStatus(ConnectionPhase.Connected, acc.Username, "Connected");
                    if (snap.Settings.NotifyConnected)
                        AutoStartAndNotify.Notify("gimmewifi", $"Connected as {acc.Username}");
                    return;
                }

                _store.RecordAccountResult(acc.Id, false);
                _store.LogActivity("Login Attempt Failed", $"{acc.Username}: {outcome.Message}", false);
                if (!outcome.InvalidCredentials) break;
            }

            SetStatus(ConnectionPhase.AuthFailed, "", "Sign-in failed");
            if (snap.Settings.NotifyFailed)
                AutoStartAndNotify.Notify("gimmewifi", "Wi-Fi sign-in failed");
        }
        finally
        {
            _opLock.Release();
        }
    }

    public async Task DisconnectNowAsync(CancellationToken ct = default)
    {
        await _opLock.WaitAsync(ct);
        try
        {
            var user = _status.ActiveAccount;
            _manuallyDisconnected = true;
            SetStatus(ConnectionPhase.Disconnecting, user, "Disconnecting...");

            var snap = _store.Snapshot();
            if (string.IsNullOrEmpty(user) && snap.Accounts.Count > 0)
                user = snap.Accounts[0].Username;

            await _client.LogoutSophosAsync(snap.Settings.PortalUrl, user, ct);
            _store.LogActivity("Disconnected", "Signed out from captive portal", true);
            SetStatus(ConnectionPhase.LoginRequired, "", "Disconnected");
        }
        finally
        {
            _opLock.Release();
        }
    }
}
