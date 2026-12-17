//! Live install status and update checking.
use serde_json::{json, Value};
use std::{fs, path::Path, time::Duration};

const VERSION_URL: &str = "https://github.com/snowtimmyyt-tech/vibehack/releases/download/v0.1.0/version.txt";
pub const DOWNLOAD: &str = "https://github.com/snowtimmyyt-tech/vibehack/releases/download/v0.1.0/VIBEHACK-Setup.exe";

pub fn has_client(mods: &Path) -> bool {
    fs::read_dir(mods).map(|entries| entries.flatten().any(|e| {
        let n = e.file_name().to_string_lossy().into_owned();
        n.starts_with("vibehack-") && n.ends_with(".jar")
    })).unwrap_or(false)
}

pub fn check(minecraft: &Path, game: &Path) -> Value {
    let mods = game.join("mods");
    json!({
        "minecraft": minecraft.join("launcher_profiles.json").is_file(),
        "client": has_client(&mods),
        "fabric": mods.join("fabric-api.jar").is_file(),
    })
}

fn parse(v: &str) -> Option<[u32; 3]> {
    let p: Vec<u32> = v.trim().split('.').map(|x| x.parse().ok()).collect::<Option<_>>()?;
    p.try_into().ok()
}

pub fn check_update(current: &str) -> Result<Value, String> {
    let body = ureq::get(VERSION_URL).timeout(Duration::from_secs(6)).call()
        .map_err(|e| format!("Couldn't check for updates: {e}"))?
        .into_string().map_err(|e| e.to_string())?;
    let latest = parse(&body).ok_or("Couldn't read the latest version")?;
    let mine = parse(current).ok_or("Couldn't read this version")?;
    Ok(json!({ "current": current, "latest": body.trim(), "newer": latest > mine }))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn versions_compare_by_number() {
        assert!(parse("2.10.0") > parse("2.9.9"));
        assert!(parse("3.0.0") > parse("2.9.0"));
        assert_eq!(parse("2.9.0\n"), parse("2.9.0"));
        assert_eq!(parse("<html>"), None);
    }

    #[test]
    fn launcher_and_mod_versions_match() {
        let props = include_str!("../../../gradle.properties");
        let v = props.lines().find_map(|l| l.strip_prefix("mod_version=")).unwrap();
        assert_eq!(v.trim(), env!("CARGO_PKG_VERSION"));
    }

    #[test]
    fn status_reflects_real_files() {
        let root = std::env::temp_dir().join(format!("vibe-status-{}", std::process::id()));
        let (mc, game) = (root.join("mc"), root.join("game"));
        fs::create_dir_all(&mc).unwrap();
        fs::create_dir_all(game.join("mods")).unwrap();
        assert_eq!(check(&mc, &game), json!({"minecraft": false, "client": false, "fabric": false}));
        fs::write(mc.join("launcher_profiles.json"), "{}").unwrap();
        fs::write(game.join("mods/vibehack-2.9.0.jar"), "").unwrap();
        assert_eq!(check(&mc, &game), json!({"minecraft": true, "client": true, "fabric": false}));
        fs::write(game.join("mods/fabric-api.jar"), "").unwrap();
        assert_eq!(check(&mc, &game), json!({"minecraft": true, "client": true, "fabric": true}));
        fs::remove_dir_all(root).unwrap();
    }
}
