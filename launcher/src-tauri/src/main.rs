#![windows_subsystem = "windows"]
mod mods;
use serde_json::Value;
use std::{env, fs, path::PathBuf, process::Command};

fn appdata() -> Result<PathBuf, String> {
    env::var("APPDATA").map(PathBuf::from).map_err(|_| "APPDATA is not set".into())
}

const VERSIONS: [&str; 19] = ["1.20", "1.20.1", "1.20.2", "1.20.3", "1.20.4", "1.20.5", "1.20.6", "1.21", "1.21.1", "1.21.2", "1.21.3", "1.21.4", "1.21.5", "1.21.6", "1.21.7", "1.21.8", "1.21.9", "1.21.10", "1.21.11"];

fn game_dir(version: &str) -> Result<PathBuf, String> {
    if !VERSIONS.contains(&version) { return Err(format!("Unsupported version: {version}")); }
    let root = appdata()?.join(".vibeclient");
    Ok(if version == "1.21.1" { root } else { root.join("versions").join(version) })
}

fn open_dir(version: &str, name: &str) -> Result<(), String> {
    let dir = game_dir(version)?.join(name);
    fs::create_dir_all(&dir).map_err(|e| e.to_string())?;
    Command::new("explorer").arg(dir).spawn().map_err(|e| e.to_string())?;
    Ok(())
}

#[tauri::command]
fn open_mods(version: String) -> Result<(), String> { open_dir(&version, "mods") }

#[tauri::command]
fn open_logs(version: String) -> Result<(), String> { open_dir(&version, "logs") }

/// The Minecraft Launcher preselects the most recently used installation.
fn select_profile(version: &str) -> Result<(), String> {
    game_dir(version)?;
    let path = appdata()?.join(".minecraft").join("launcher_profiles.json");
    let text = fs::read_to_string(&path).map_err(|e| e.to_string())?;
    let mut json: Value = serde_json::from_str(&text).map_err(|e| e.to_string())?;
    let key = if version == "1.21.1" { "vibeclient".to_string() } else { format!("vibeclient-{version}") };
    let profile = json.get_mut("profiles").and_then(|p| p.get_mut(&key)).ok_or("Profile not found. Run the installer again.")?;
    let secs = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_err(|e| e.to_string())?.as_secs();
    profile["lastUsed"] = Value::String(iso(secs));
    let tmp = path.with_extension("json.vibe-tmp");
    fs::write(&tmp, serde_json::to_string_pretty(&json).map_err(|e| e.to_string())?).map_err(|e| e.to_string())?;
    fs::rename(tmp, path).map_err(|e| e.to_string())
}

fn iso(secs: u64) -> String {
    let (days, t) = ((secs / 86400) as i64, secs % 86400);
    let z = days + 719468;
    let era = z / 146097;
    let doe = z - era * 146097;
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let y = yoe + era * 400 + i64::from(m <= 2);
    format!("{y:04}-{m:02}-{d:02}T{:02}:{:02}:{:02}.000Z", t / 3600, t / 60 % 60, t % 60)
}

#[cfg(test)]
mod tests {
    #[test]
    fn iso_dates() {
        assert_eq!(super::iso(0), "1970-01-01T00:00:00.000Z");
        assert_eq!(super::iso(1709251199), "2024-02-29T23:59:59.000Z");
    }
}

#[tauri::command]
fn play(version: String) -> Result<(), String> {
    select_profile(&version)?;
    for var in ["ProgramFiles(x86)", "ProgramFiles"] {
        if let Ok(base) = env::var(var) {
            let exe = PathBuf::from(base).join("Minecraft Launcher").join("MinecraftLauncher.exe");
            if exe.exists() {
                Command::new(exe).spawn().map_err(|e| e.to_string())?;
                return Ok(());
            }
        }
    }
    // Microsoft Store / Xbox app version of the launcher
    let ok = Command::new("explorer")
        .arg(r"shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft")
        .spawn();
    ok.map(|_| ()).map_err(|e| format!("Couldn't open the Minecraft Launcher: {e}"))
}

fn mods_dir(version: &str) -> Result<PathBuf, String> { Ok(game_dir(version)?.join("mods")) }

#[tauri::command(async)]
fn list_mods(version: String) -> Result<Vec<Value>, String> { mods::list(&mods_dir(&version)?) }

#[tauri::command(async)]
fn toggle_mod(version: String, name: String, enabled: bool) -> Result<(), String> { mods::set_enabled(&mods_dir(&version)?, &name, enabled) }

#[tauri::command(async)]
fn remove_mod(version: String, name: String) -> Result<(), String> { mods::remove(&mods_dir(&version)?, &name) }

#[tauri::command(async)]
fn search_mods(version: String, query: String) -> Result<Value, String> { game_dir(&version)?; mods::search(&version, &query) }

#[tauri::command(async)]
fn install_mod(version: String, project: String) -> Result<Vec<String>, String> { mods::install(&mods_dir(&version)?, &version, &project) }

fn main() {
    tauri::Builder::default()
        .invoke_handler(tauri::generate_handler![play, open_mods, open_logs, list_mods, toggle_mod, remove_mod, search_mods, install_mod])
        .run(tauri::generate_context!())
        .expect("failed to start VIBECLIENT");
}
