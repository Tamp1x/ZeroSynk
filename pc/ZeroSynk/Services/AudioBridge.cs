using NAudio.Wave;

namespace ZeroSynk.Services;

/// <summary>
/// Plays the phone's sound on the PC. The phone streams raw PCM16 mono over the WebSocket
/// (binary frames); chunks land in a <see cref="BufferedWaveProvider"/> that plays through
/// the default output device. Chunks that arrive too late (buffer overgrown — network hiccup,
/// paused stream) are dropped instead of queued, so playback never drifts behind.
/// </summary>
public sealed class AudioBridge : IDisposable
{
    private const int TargetBufferMs = 200;
    private const int MaxBufferMs = 400;

    private readonly object _gate = new();
    private BufferedWaveProvider? _buffer;
    private IWavePlayer? _out;
    private int _sampleRate;
    private bool _running;

    /// <summary>Master switch (settings: "звук телефона на ПК").</summary>
    public bool Enabled { get; set; }

    /// <summary>True while audio is actually being played.</summary>
    public bool IsRunning { get; private set; }

    /// <summary>Raised when playback starts/stops (so the UI can show state).</summary>
    public event Action<bool>? RunningChanged;

    /// <summary>
    /// Called when the phone announces its stream format ("audioCfg"). Reconfigures the
    /// output if the rate changed; returns true if the bridge is ready to accept frames.
    /// </summary>
    public bool Configure(int sampleRate)
    {
        if (sampleRate is < 8000 or > 192000) return false;
        lock (_gate)
        {
            if (_running && _sampleRate == sampleRate) return true;
            StopLocked();
            _sampleRate = sampleRate;
            return Enabled;
        }
    }

    /// <summary>Ingest one PCM16 mono chunk (binary WebSocket frame).</summary>
    public void Write(byte[] data, int offset, int count)
    {
        if (count <= 0) return;
        lock (_gate)
        {
            if (!Enabled) return;
            if (!_running && _sampleRate > 0) StartLocked();
            if (!_running || _buffer is null) return;

            // Drop audio that arrived after a pause — otherwise it would play late, all at once.
            var bufferedMs = _buffer.BufferedDuration.TotalMilliseconds;
            if (bufferedMs > MaxBufferMs) return;

            _buffer.AddSamples(data, offset, count);
        }
    }

    /// <summary>Apply a settings change (enabled flag) — starts/stops as needed.</summary>
    public void SetEnabled(bool enabled)
    {
        lock (_gate)
        {
            Enabled = enabled;
            if (!enabled) StopLocked();
            else if (_sampleRate > 0 && _buffer is not null && !_running) StartLocked();
        }
    }

    /// <summary>Called when the phone disconnects — silence the output.</summary>
    public void OnClientDisconnected()
    {
        lock (_gate) StopLocked();
    }

    private void StartLocked()
    {
        try
        {
            _buffer = new BufferedWaveProvider(new WaveFormat(_sampleRate, 16, 1))
            {
                BufferDuration = TimeSpan.FromMilliseconds(MaxBufferMs * 2),
                DiscardOnBufferOverflow = true,
            };
            _out = new WaveOutEvent { DesiredLatency = 150 };
            _out.Init(_buffer);
            _out.Play();
            _running = true;
            IsRunning = true;
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"AudioBridge: init failed: {ex.Message}");
            StopLocked();
            return;
        }
        try { RunningChanged?.Invoke(true); } catch { /* UI gone */ }
    }

    private void StopLocked()
    {
        try { _out?.Stop(); _out?.Dispose(); } catch { /* device already gone */ }
        _out = null;
        _buffer = null;
        if (_running || IsRunning)
        {
            _running = false;
            IsRunning = false;
            try { RunningChanged?.Invoke(false); } catch { /* UI gone */ }
        }
    }

    public void Dispose()
    {
        lock (_gate)
        {
            StopLocked();
            _sampleRate = 0;
        }
    }
}
