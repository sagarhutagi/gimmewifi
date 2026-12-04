using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace gimmewifi.Services;

public sealed class AccountRecord
{
    public long Id { get; set; }
    public string Username { get; set; } = "";
    public string EncryptedPassword { get; set; } = "";
    public int Priority { get; set; }
    public bool IsEnabled { get; set; } = true;
    public bool IsDefault { get; set; }
    public long LastSuccessAt { get; set; }
    public int SuccessCount { get; set; }
    public int FailureCount { get; set; }
}

public sealed class ActivityRecord
{
    public long Id { get; set; }
    public string Title { get; set; } = "";
    public string Detail { get; set; } = "";
    public bool Success { get; set; }
    public long Timestamp { get; set; }
}

public sealed class AppSettingsData
{
    public bool AutoLogin { get; set; } = true;
    public bool StartOnBoot { get; set; } = true;
    public bool NotifyConnected { get; set; } = true;
    public bool NotifyFailed { get; set; } = true;
    public string PortalUrl { get; set; } = "https://rr.pes.edu:8090/";
}

public sealed class PersistedState
{
    public long NextId { get; set; } = 1;
    public List<AccountRecord> Accounts { get; set; } = new();
    public List<ActivityRecord> Activity { get; set; } = new();
    public AppSettingsData Settings { get; set; } = new();
}

public sealed class CryptoStore
{
    public const int MaxActivityHistory = 100;
    private readonly object _gate = new();
    private readonly string _statePath;
    private readonly byte[] _key;
    private PersistedState _state;

    public CryptoStore(string? customConfigDir = null)
    {
        var baseDir = customConfigDir ?? Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData),
            "gimmewifi"
        );
        Directory.CreateDirectory(baseDir);
        _statePath = Path.Combine(baseDir, "state.json");
        _key = LoadOrCreateKey(Path.Combine(baseDir, ".key"));
        _state = LoadState();
    }

    private static byte[] LoadOrCreateKey(string keyPath)
    {
        if (File.Exists(keyPath))
        {
            var existing = File.ReadAllBytes(keyPath);
            if (existing.Length == 32) return existing;
        }
        var key = RandomNumberGenerator.GetBytes(32);
        File.WriteAllBytes(keyPath, key);
        if (!OperatingSystem.IsWindows())
        {
            try { File.SetUnixFileMode(keyPath, UnixFileMode.UserRead | UnixFileMode.UserWrite); } catch { }
        }
        return key;
    }

    private PersistedState LoadState()
    {
        if (File.Exists(_statePath))
        {
            try
            {
                var json = File.ReadAllText(_statePath);
                var loaded = JsonSerializer.Deserialize<PersistedState>(json);
                if (loaded != null)
                {
                    if (string.IsNullOrWhiteSpace(loaded.Settings.PortalUrl))
                        loaded.Settings.PortalUrl = "https://rr.pes.edu:8090/";
                    if (loaded.NextId < 1) loaded.NextId = 1;
                    return loaded;
                }
            }
            catch { }
        }
        return new PersistedState();
    }

    private void SaveLocked()
    {
        var json = JsonSerializer.Serialize(_state, new JsonSerializerOptions { WriteIndented = true });
        File.WriteAllText(_statePath, json);
    }

    public string Encrypt(string plaintext)
    {
        if (string.IsNullOrEmpty(plaintext))
            throw new ArgumentException("Password cannot be empty");

        var nonce = RandomNumberGenerator.GetBytes(12);
        var plainBytes = Encoding.UTF8.GetBytes(plaintext);
        var cipherBytes = new byte[plainBytes.Length];
        var tag = new byte[16];

        using var aes = new AesGcm(_key, 16);
        aes.Encrypt(nonce, plainBytes, cipherBytes, tag);

        var combined = new byte[nonce.Length + tag.Length + cipherBytes.Length];
        Buffer.BlockCopy(nonce, 0, combined, 0, nonce.Length);
        Buffer.BlockCopy(tag, 0, combined, nonce.Length, tag.Length);
        Buffer.BlockCopy(cipherBytes, 0, combined, nonce.Length + tag.Length, cipherBytes.Length);
        return Convert.ToBase64String(combined);
    }

    public string Decrypt(string payload)
    {
        var combined = Convert.FromBase64String(payload);
        if (combined.Length < 28) throw new CryptographicException("Invalid payload");
        var nonce = combined.AsSpan(0, 12);
        var tag = combined.AsSpan(12, 16);
        var cipherBytes = combined.AsSpan(28);
        var plainBytes = new byte[cipherBytes.Length];

        using var aes = new AesGcm(_key, 16);
        aes.Decrypt(nonce, cipherBytes, tag, plainBytes);
        return Encoding.UTF8.GetString(plainBytes);
    }

    public PersistedState Snapshot()
    {
        lock (_gate)
        {
            return new PersistedState
            {
                NextId = _state.NextId,
                Accounts = _state.Accounts.Select(a => new AccountRecord
                {
                    Id = a.Id,
                    Username = a.Username,
                    EncryptedPassword = a.EncryptedPassword,
                    Priority = a.Priority,
                    IsEnabled = a.IsEnabled,
                    IsDefault = a.IsDefault,
                    LastSuccessAt = a.LastSuccessAt,
                    SuccessCount = a.SuccessCount,
                    FailureCount = a.FailureCount
                }).ToList(),
                Activity = _state.Activity.ToList(),
                Settings = new AppSettingsData
                {
                    AutoLogin = _state.Settings.AutoLogin,
                    StartOnBoot = _state.Settings.StartOnBoot,
                    NotifyConnected = _state.Settings.NotifyConnected,
                    NotifyFailed = _state.Settings.NotifyFailed,
                    PortalUrl = _state.Settings.PortalUrl
                }
            };
        }
    }

    public AccountRecord AddAccount(string username, string password)
    {
        lock (_gate)
        {
            var id = _state.NextId++;
            var acc = new AccountRecord
            {
                Id = id,
                Username = username.Trim(),
                EncryptedPassword = Encrypt(password),
                Priority = _state.Accounts.Count + 1,
                IsEnabled = true,
                IsDefault = _state.Accounts.Count == 0
            };
            _state.Accounts.Add(acc);
            SaveLocked();
            return acc;
        }
    }

    public void DeleteAccount(long id)
    {
        lock (_gate)
        {
            var wasDefault = _state.Accounts.FirstOrDefault(a => a.Id == id)?.IsDefault == true;
            _state.Accounts.RemoveAll(a => a.Id == id);
            if (wasDefault && _state.Accounts.Count > 0)
                _state.Accounts[0].IsDefault = true;
            SaveLocked();
        }
    }

    public void SetDefaultAccount(long id)
    {
        lock (_gate)
        {
            foreach (var a in _state.Accounts)
                a.IsDefault = a.Id == id;
            SaveLocked();
        }
    }

    public void SetAccountEnabled(long id, bool enabled)
    {
        lock (_gate)
        {
            var acc = _state.Accounts.FirstOrDefault(a => a.Id == id);
            if (acc != null) acc.IsEnabled = enabled;
            SaveLocked();
        }
    }

    public void RecordAccountResult(long id, bool success)
    {
        lock (_gate)
        {
            var acc = _state.Accounts.FirstOrDefault(a => a.Id == id);
            if (acc != null)
            {
                if (success)
                {
                    acc.SuccessCount++;
                    acc.LastSuccessAt = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
                }
                else
                {
                    acc.FailureCount++;
                }
            }
            SaveLocked();
        }
    }

    public void LogActivity(string title, string detail, bool success)
    {
        lock (_gate)
        {
            _state.Activity.Insert(0, new ActivityRecord
            {
                Id = _state.NextId++,
                Title = title,
                Detail = detail,
                Success = success,
                Timestamp = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()
            });
            if (_state.Activity.Count > MaxActivityHistory)
                _state.Activity.RemoveRange(MaxActivityHistory, _state.Activity.Count - MaxActivityHistory);
            SaveLocked();
        }
    }

    public void ClearActivity()
    {
        lock (_gate)
        {
            _state.Activity.Clear();
            SaveLocked();
        }
    }

    public void UpdateSettings(Action<AppSettingsData> update)
    {
        lock (_gate)
        {
            update(_state.Settings);
            SaveLocked();
        }
    }
}
