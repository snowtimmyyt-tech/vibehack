//! Mod manager for %APPDATA%\.vibehack\mods
use serde_json::{json, Value};
use sha2::{Digest, Sha512};
use std::{collections::HashSet, fs, io::Read, path::{Path, PathBuf}, time::Duration};

const API: &str = "https://api.modrinth.com/v2";
const FABRIC_API_ID: &str = "P7dR8mSH"; // already shipped by the installer

type R<T> = Result<T, String>;
fn err(e: impl std::fmt::Display) -> String { e.to_string() }

fn locked(name: &str) -> bool {
    name == "fabric-api.jar" || name == "meteor-client.jar" || name.starts_with("baritone-") || name.starts_with("vibehack-")
}

fn safe_name(name: &str) -> R<&str> {
    if name.is_empty() || name.contains(['/', '\\', ':']) || name.starts_with('.') || !name.ends_with(".jar") {
        return Err(format!("Unsafe file name: {name}"));
    }
    Ok(name)
}

pub fn list(dir: &Path) -> R<Vec<Value>> {
    fs::create_dir_all(dir).map_err(err)?;
    let mut out = vec![];
    for entry in fs::read_dir(dir).map_err(err)? {
        let file = entry.map_err(err)?.file_name().to_string_lossy().into_owned();
        let (name, enabled) = match file.strip_suffix(".disabled") {
            Some(n) => (n.to_string(), false),
            None => (file.clone(), true),
        };
        if name.ends_with(".jar") {
            out.push(json!({ "name": name, "enabled": enabled, "locked": locked(&name) }));
        }
    }
    out.sort_by_key(|m| m["name"].as_str().unwrap_or("").to_lowercase());
    Ok(out)
}

pub fn set_enabled(dir: &Path, name: &str, enabled: bool) -> R<()> {
    let on = dir.join(safe_name(name)?);
    let off = dir.join(format!("{name}.disabled"));
    if locked(name) { return Err("VIBEHACK needs this mod".into()); }
    let (from, to) = if enabled { (off, on) } else { (on, off) };
    if to.exists() { return Err("A file with that name already exists".into()); }
    fs::rename(from, to).map_err(err)
}

/// Moves the mod into ../removed-mods so it can be recovered.
pub fn remove(dir: &Path, name: &str) -> R<()> {
    safe_name(name)?;
    if locked(name) { return Err("VIBEHACK needs this mod".into()); }
    let bin = dir.parent().ok_or("No parent folder")?.join("removed-mods");
    fs::create_dir_all(&bin).map_err(err)?;
    let mut src = dir.join(name);
    if !src.exists() { src = dir.join(format!("{name}.disabled")); }
    fs::rename(src, bin.join(name)).map_err(err)
}

fn get(url: &str) -> ureq::Request {
    ureq::get(url)
        .set("User-Agent", "snowtimmyyt-tech/vibehack")
        .timeout(Duration::from_secs(60))
}

fn get_json(req: ureq::Request) -> R<Value> {
    let body = req.call().map_err(|e| format!("Couldn't reach Modrinth: {e}"))?.into_string().map_err(err)?;
    serde_json::from_str(&body).map_err(err)
}

pub fn search(game: &str, query: &str) -> R<Value> {
    let facets = json!([["categories:fabric"], [format!("versions:{game}")], ["project_type:mod"], ["client_side:required", "client_side:optional"]]).to_string();
    let v = get_json(get(&format!("{API}/search")).query("query", query).query("limit", "20").query("facets", &facets))?;
    Ok(v["hits"].clone())
}

fn manifest_path(dir: &Path) -> PathBuf { dir.join(".vibe-mods.json") }

fn id_ok(id: &str) -> R<&str> {
    if id.is_empty() || !id.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_') {
        return Err("Invalid project id".into());
    }
    Ok(id)
}

/// Installs a project and its required dependencies. Everything is downloaded
/// and hash-checked before any file is written. Returns the new file names.
pub fn install(dir: &Path, game: &str, project: &str) -> R<Vec<String>> {
    fs::create_dir_all(dir).map_err(err)?;
    let mut manifest: Value = fs::read_to_string(manifest_path(dir)).ok()
        .and_then(|s| serde_json::from_str(&s).ok()).filter(Value::is_object).unwrap_or(json!({}));
    let mut queue = vec![project.to_string()];
    let mut seen = HashSet::new();
    let mut staged: Vec<(String, String, Vec<u8>)> = vec![];
    while let Some(id) = queue.pop() {
        if id == FABRIC_API_ID || !seen.insert(id.clone()) { continue; }
        if let Some(f) = manifest[&id].as_str() {
            if dir.join(f).exists() || dir.join(format!("{f}.disabled")).exists() { continue; }
        }
        let versions = get_json(get(&format!("{API}/project/{}/version", id_ok(&id)?))
            .query("loaders", r#"["fabric"]"#).query("game_versions", &json!([game]).to_string()))?;
        let list = versions.as_array().ok_or("Unexpected reply from Modrinth")?;
        let v = list.iter().find(|v| v["version_type"] == "release").or(list.first())
            .ok_or(format!("No Fabric {game} version of {id}"))?;
        for d in v["dependencies"].as_array().into_iter().flatten() {
            if d["dependency_type"] == "required" {
                if let Some(p) = d["project_id"].as_str() { queue.push(p.to_string()); }
            }
        }
        let files = v["files"].as_array().ok_or("Version has no files")?;
        let f = files.iter().find(|f| f["primary"] == true).or(files.first()).ok_or("Version has no files")?;
        let name = safe_name(f["filename"].as_str().unwrap_or(""))?.to_string();
        let url = f["url"].as_str().unwrap_or("");
        if !url.starts_with("https://cdn.modrinth.com/") { return Err("Refusing to download from an unknown host".into()); }
        let mut bytes = vec![];
        get(url).call().map_err(err)?.into_reader().take(300 << 20).read_to_end(&mut bytes).map_err(err)?;
        let hash: String = Sha512::digest(&bytes).iter().map(|b| format!("{b:02x}")).collect();
        if f["hashes"]["sha512"].as_str() != Some(hash.as_str()) { return Err(format!("{name} failed its integrity check")); }
        staged.push((id, name, bytes));
    }
    let mut added = vec![];
    for (id, name, bytes) in staged {
        if !dir.join(&name).exists() && !dir.join(format!("{name}.disabled")).exists() {
            fs::write(dir.join(&name), bytes).map_err(err)?;
            added.push(name.clone());
        }
        manifest[id] = json!(name);
    }
    fs::write(manifest_path(dir), manifest.to_string()).map_err(err)?;
    Ok(added)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp(tag: &str) -> PathBuf {
        let d = std::env::temp_dir().join(format!("vibe-test-{tag}-{}", std::process::id())).join("mods");
        fs::create_dir_all(&d).unwrap();
        d
    }

    #[test]
    fn toggle_and_remove() {
        let d = temp("toggle");
        fs::write(d.join("a.jar"), "x").unwrap();
        set_enabled(&d, "a.jar", false).unwrap();
        assert_eq!(list(&d).unwrap()[0]["enabled"], false);
        set_enabled(&d, "a.jar", true).unwrap();
        remove(&d, "a.jar").unwrap();
        assert!(list(&d).unwrap().is_empty());
        assert!(d.parent().unwrap().join("removed-mods/a.jar").exists());
    }

    #[test]
    fn protects_required_mods_and_paths() {
        let d = temp("protect");
        fs::write(d.join("fabric-api.jar"), "x").unwrap();
        assert!(remove(&d, "fabric-api.jar").is_err());
        assert!(set_enabled(&d, "vibehack-0.2.0.jar", false).is_err());
        assert!(remove(&d, "../evil.jar").is_err());
    }

    #[test]
    fn live_search_and_install_with_dependencies() {
        assert!(!search("1.21.1", "sodium").unwrap().as_array().unwrap().is_empty());
        let d = temp("live");
        let added = install(&d, "1.21.1", "modmenu").unwrap();
        assert!(added.len() >= 2, "expected Mod Menu plus a dependency, got {added:?}");
        assert!(install(&d, "1.21.1", "modmenu").unwrap().iter().all(|f| !added.contains(f)));
    }
}
