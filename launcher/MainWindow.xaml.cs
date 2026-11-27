using System.ComponentModel;
using System.Diagnostics;
using System.IO;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using System.Windows;
using System.Windows.Controls;

namespace McMax2Launcher;

public partial class MainWindow : Window
{
    private sealed class LauncherConfig
    {
        public string Username { get; set; } = "McMaxPlayer";
        public string RamGb { get; set; } = "10";
        public string Resolution { get; set; } = "1920x1080";
        public string ShaderPreset { get; set; } = "light";
        public string DhDistance { get; set; } = "256";
        public bool Fullscreen { get; set; } = false;
        public bool Offline { get; set; } = true;
    }

    private readonly string _rootDir;
    private readonly string _configPath;
    private readonly Queue<string> _logLines = new();
    private readonly object _logLock = new();
    private Process? _activeProcess;
    private bool _logFlushPending;

    public MainWindow()
    {
        InitializeComponent();
        _rootDir = ResolveProjectRoot();
        _configPath = Path.Combine(_rootDir, "launcher-config.json");
        WorkspacePathText.Text = $"Workspace: {_rootDir}";
        LoadConfig();
        RefreshSaveSummary();
        AppendLog($"McMax 2 Launcher initialized in: {_rootDir}");
    }

    private static string ResolveProjectRoot()
    {
        var dir = new DirectoryInfo(AppContext.BaseDirectory);
        while (dir != null)
        {
            if (File.Exists(Path.Combine(dir.FullName, "gradlew.bat")))
            {
                return dir.FullName;
            }
            dir = dir.Parent;
        }
        const string canonical = @"C:\Games\McMax2";
        return Directory.Exists(canonical) ? canonical : AppContext.BaseDirectory;
    }

    private void RefreshSaveSummary()
    {
        try
        {
            string savesDir = Path.Combine(_rootDir, ".playtest", "saves");
            int worldCount = Directory.Exists(savesDir) ? Directory.GetDirectories(savesDir).Length : 0;
            bool hasModels = Directory.Exists(Path.Combine(_rootDir, ".playtest", "terrain-diffusion-models"));
            SaveCountText.Text = $"Worlds: {worldCount}  ·  Terrain Cache: {(hasModels ? "Ready" : "Will download on first launch")}";
        }
        catch
        {
            SaveCountText.Text = "Ready";
        }
    }

    private static string SelectedTag(ComboBox box, string fallback)
    {
        return (box.SelectedItem as ComboBoxItem)?.Tag?.ToString() ?? fallback;
    }

    private static void SelectByTag(ComboBox box, string tag)
    {
        foreach (var item in box.Items)
        {
            if (item is ComboBoxItem cbi && string.Equals(cbi.Tag?.ToString(), tag, StringComparison.OrdinalIgnoreCase))
            {
                box.SelectedItem = cbi;
                return;
            }
        }
    }

    private LauncherConfig ReadUiConfig() => new()
    {
        Username = string.IsNullOrWhiteSpace(UsernameBox.Text) ? "McMaxPlayer" : UsernameBox.Text.Trim(),
        RamGb = SelectedTag(RamCombo, "10"),
        Resolution = SelectedTag(ResolutionCombo, "1920x1080"),
        ShaderPreset = SelectedTag(ShaderCombo, "light"),
        DhDistance = SelectedTag(DhCombo, "256"),
        Fullscreen = FullscreenCheck.IsChecked == true,
        Offline = OfflineCheck.IsChecked == true
    };

    private void LoadConfig()
    {
        try
        {
            if (!File.Exists(_configPath)) return;
            var cfg = JsonSerializer.Deserialize<LauncherConfig>(File.ReadAllText(_configPath));
            if (cfg == null) return;
            UsernameBox.Text = string.IsNullOrWhiteSpace(cfg.Username) ? "McMaxPlayer" : cfg.Username;
            SelectByTag(RamCombo, cfg.RamGb);
            SelectByTag(ResolutionCombo, cfg.Resolution);
            SelectByTag(ShaderCombo, cfg.ShaderPreset);
            SelectByTag(DhCombo, cfg.DhDistance);
            FullscreenCheck.IsChecked = cfg.Fullscreen;
            OfflineCheck.IsChecked = cfg.Offline;
        }
        catch
        {
            // Keep clean defaults if config is corrupted
        }
    }

    private void SaveAndApplyGameSettings(LauncherConfig cfg)
    {
        Directory.CreateDirectory(_rootDir);
        File.WriteAllText(_configPath, JsonSerializer.Serialize(cfg, new JsonSerializerOptions { WriteIndented = true }));

        string playtestDir = Path.Combine(_rootDir, ".playtest");
        string configDir = Path.Combine(playtestDir, "config");
        string shaderDir = Path.Combine(playtestDir, "shaderpacks");
        Directory.CreateDirectory(configDir);
        Directory.CreateDirectory(shaderDir);

        // 1. Iris shader enable/disable
        string irisPath = Path.Combine(configDir, "iris.properties");
        bool enableShaders = cfg.ShaderPreset != "off";
        File.WriteAllText(irisPath,
            $"shaderPack=McMax-Watershed-Light.zip{Environment.NewLine}enableShaders={(enableShaders ? "true" : "false")}{Environment.NewLine}");

        // 2. Watershed Light profile overrides
        if (enableShaders)
        {
            string shaderOptsPath = Path.Combine(shaderDir, "McMax-Watershed-Light.zip.txt");
            var sb = new StringBuilder();
            sb.AppendLine($"# Configured by McMax 2 Launcher ({DateTime.Now:yyyy-MM-dd HH:mm})");
            switch (cfg.ShaderPreset)
            {
                case "cumulus":
                    sb.AppendLine("V_CLOUDS=1");
                    sb.AppendLine("AO=1");
                    sb.AppendLine("VOL_LIGHT=2");
                    sb.AppendLine("SHADOW_DISTANCE_SLIDER=1");
                    sb.AppendLine("BLOOM_SAMPLES=3.0");
                    break;
                case "exploration":
                    sb.AppendLine("V_CLOUDS=0");
                    sb.AppendLine("AO=0");
                    sb.AppendLine("VOL_LIGHT=0");
                    sb.AppendLine("SHADOW_DISTANCE_SLIDER=0");
                    sb.AppendLine("BLOOM_SAMPLES=2.0");
                    break;
                default: // "light"
                    sb.AppendLine("V_CLOUDS=0");
                    sb.AppendLine("AO=1");
                    sb.AppendLine("VOL_LIGHT=2");
                    sb.AppendLine("SHADOW_DISTANCE_SLIDER=1");
                    sb.AppendLine("BLOOM_SAMPLES=3.0");
                    break;
            }
            File.WriteAllText(shaderOptsPath, sb.ToString());
        }

        // 3. Distant Horizons LOD radius
        string dhTomlPath = Path.Combine(configDir, "DistantHorizons.toml");
        if (!File.Exists(dhTomlPath))
        {
            string templatePath = Path.Combine(_rootDir, "pack", "overrides", "config", "DistantHorizons.toml");
            if (File.Exists(templatePath)) File.Copy(templatePath, dhTomlPath, overwrite: true);
        }
        if (File.Exists(dhTomlPath))
        {
            string toml = File.ReadAllText(dhTomlPath);
            if (Regex.IsMatch(toml, @"(?m)^(\s*lodChunkRenderDistanceRadius\s*=\s*)\d+"))
            {
                toml = Regex.Replace(toml, @"(?m)^(\s*lodChunkRenderDistanceRadius\s*=\s*)\d+", $"${{1}}{cfg.DhDistance}");
                File.WriteAllText(dhTomlPath, toml);
            }
        }
    }

    private void RunGradleTask(string statusLabel, string gradleArgs)
    {
        if (_activeProcess != null)
        {
            MessageBox.Show("Another McMax task or client is already running.", "McMax 2 Launcher",
                MessageBoxButton.OK, MessageBoxImage.Information);
            return;
        }

        string gradlew = Path.Combine(_rootDir, "gradlew.bat");
        if (!File.Exists(gradlew))
        {
            MessageBox.Show($"Could not locate gradlew.bat inside:\n{_rootDir}", "Workspace Not Found",
                MessageBoxButton.OK, MessageBoxImage.Error);
            return;
        }

        SetRunningState(true, statusLabel);
        AppendLog($"──────────────────────────────────────────────");
        AppendLog($"> gradlew.bat {gradleArgs}");

        var psi = new ProcessStartInfo
        {
            FileName = "cmd.exe",
            Arguments = $"/c \"\"{gradlew}\" {gradleArgs}\"",
            WorkingDirectory = _rootDir,
            UseShellExecute = false,
            CreateNoWindow = true,
            RedirectStandardOutput = true,
            RedirectStandardError = true
        };

        var proc = new Process { StartInfo = psi, EnableRaisingEvents = true };
        proc.OutputDataReceived += (_, e) => { if (e.Data != null) AppendLog(e.Data); };
        proc.ErrorDataReceived += (_, e) => { if (e.Data != null) AppendLog("[STDERR] " + e.Data); };
        proc.Exited += (_, _) =>
        {
            int code = -1;
            try { code = proc.ExitCode; } catch { }
            Dispatcher.BeginInvoke(() =>
            {
                _activeProcess = null;
                SetRunningState(false, code == 0 ? $"Finished: {statusLabel}" : $"Task exited (code {code})");
                RefreshSaveSummary();
            });
            proc.Dispose();
        };

        try
        {
            _activeProcess = proc;
            proc.Start();
            proc.BeginOutputReadLine();
            proc.BeginErrorReadLine();
        }
        catch (Exception ex)
        {
            _activeProcess = null;
            SetRunningState(false, "Launch failed: " + ex.Message);
            AppendLog("ERROR: " + ex);
        }
    }

    private void SetRunningState(bool running, string status)
    {
        PlayButton.IsEnabled = !running;
        BuildPackButton.IsEnabled = !running;
        RunTestsButton.IsEnabled = !running;
        StopButton.IsEnabled = running;
        StatusText.Text = status;
    }

    private void AppendLog(string line)
    {
        lock (_logLock)
        {
            _logLines.Enqueue(line);
            while (_logLines.Count > 1200) _logLines.Dequeue();
            if (_logFlushPending) return;
            _logFlushPending = true;
        }

        Dispatcher.BeginInvoke(() =>
        {
            string text;
            lock (_logLock)
            {
                _logFlushPending = false;
                text = string.Join(Environment.NewLine, _logLines);
            }
            ConsoleBox.Text = text;
            ConsoleBox.CaretIndex = text.Length;
            ConsoleBox.ScrollToEnd();
        });
    }

    private void PlayButton_Click(object sender, RoutedEventArgs e)
    {
        var cfg = ReadUiConfig();
        try
        {
            SaveAndApplyGameSettings(cfg);
        }
        catch (Exception ex)
        {
            AppendLog("Warning applying settings: " + ex.Message);
        }

        string[] parts = cfg.Resolution.Split('x');
        string w = parts.Length == 2 ? parts[0] : "1920";
        string h = parts.Length == 2 ? parts[1] : "1080";
        string safeUser = Regex.Replace(cfg.Username, @"[^A-Za-z0-9_]", "");
        if (string.IsNullOrEmpty(safeUser)) safeUser = "McMaxPlayer";

        var args = new StringBuilder();
        if (cfg.Offline) args.Append("--offline ");
        args.Append($"-Pplaytest -PmcmaxRam={cfg.RamGb} -PmcmaxUser={safeUser} -PmcmaxWidth={w} -PmcmaxHeight={h} ");
        if (cfg.Fullscreen) args.Append("-PmcmaxFullscreen=true ");
        args.Append("playMcMax");

        RunGradleTask($"Launching McMax 2 ({cfg.RamGb} GB ZGC, {w}x{h})...", args.ToString());
    }

    private void StopButton_Click(object sender, RoutedEventArgs e)
    {
        var proc = _activeProcess;
        if (proc == null) return;
        try
        {
            AppendLog("Stopping active process tree...");
            proc.Kill(entireProcessTree: true);
        }
        catch (Exception ex)
        {
            AppendLog("Stop warning: " + ex.Message);
        }
    }

    private void BuildPackButton_Click(object sender, RoutedEventArgs e)
    {
        RunGradleTask("Building Alpha Pack (.mrpack & JARs)...", "build");
    }

    private void RunTestsButton_Click(object sender, RoutedEventArgs e)
    {
        RunGradleTask("Running McMax 2 Verification Tests...", "test");
    }

    private void ClearLog_Click(object sender, RoutedEventArgs e)
    {
        lock (_logLock) { _logLines.Clear(); }
        ConsoleBox.Clear();
    }

    private void OpenShellPath(string path, bool ensureDir = false)
    {
        try
        {
            if (ensureDir) Directory.CreateDirectory(path);
            if (!Directory.Exists(path) && !File.Exists(path))
            {
                MessageBox.Show($"Path not created yet:\n{path}", "McMax 2 Launcher", MessageBoxButton.OK, MessageBoxImage.Information);
                return;
            }
            Process.Start(new ProcessStartInfo(path) { UseShellExecute = true });
        }
        catch (Exception ex)
        {
            AppendLog("Open path failed: " + ex.Message);
        }
    }

    private void OpenWorlds_Click(object sender, RoutedEventArgs e) =>
        OpenShellPath(Path.Combine(_rootDir, ".playtest", "saves"), ensureDir: true);

    private void OpenScreenshots_Click(object sender, RoutedEventArgs e) =>
        OpenShellPath(Path.Combine(_rootDir, ".playtest", "screenshots"), ensureDir: true);

    private void OpenLatestLog_Click(object sender, RoutedEventArgs e) =>
        OpenShellPath(Path.Combine(_rootDir, ".playtest", "logs", "latest.log"));

    private void OpenExports_Click(object sender, RoutedEventArgs e) =>
        OpenShellPath(Path.Combine(_rootDir, "build", "distributions"), ensureDir: true);

    private void Window_Closing(object? sender, CancelEventArgs e)
    {
        try
        {
            File.WriteAllText(_configPath, JsonSerializer.Serialize(ReadUiConfig(), new JsonSerializerOptions { WriteIndented = true }));
        }
        catch { }

        if (_activeProcess != null)
        {
            var res = MessageBox.Show("McMax 2 or a build task is still running.\nStop it and exit the launcher?",
                "Confirm Exit", MessageBoxButton.YesNo, MessageBoxImage.Question);
            if (res == MessageBoxResult.No)
            {
                e.Cancel = true;
                return;
            }
            try { _activeProcess.Kill(entireProcessTree: true); } catch { }
        }
    }
}
