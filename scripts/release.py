#!/usr/bin/env python3
"""用 GITHUB_TOKEN 直接调用 GitHub API 创建/刷新 Release 并上传 jar 与 CHANGELOG。

相比 gh，这条路径只需要环境变量里的 token，不依赖本机安装 gh：
  GITHUB_TOKEN=... python3 scripts/release.py
默认仓库取 git remote origin，可用 REPO=owner/name 覆盖；TAG 默认读 gradle.properties 的 version。
"""
import json
import os
import subprocess
import sys
import urllib.error
import urllib.parse
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
API = "https://api.github.com"


def git(*args: str) -> str:
    return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()


def _version() -> str:
    with open(os.path.join(ROOT, "gradle.properties"), encoding="utf-8") as f:
        for line in f:
            if line.strip().startswith("version"):
                return line.split("=", 1)[1].strip()
    raise SystemExit("gradle.properties 里找不到 version=")


def repo_slug() -> str:
    if os.environ.get("REPO"):
        return os.environ["REPO"]
    url = git("remote", "get-url", "origin")
    if url.startswith("git@") and ":" in url:
        # git@github.com:owner/name.git -> https://github.com/owner/name
        host, path = url.split(":", 1)
        url = host.split("@", 1)[1] + "/" + path
    if url.endswith(".git"):
        url = url[:-4]
    if "github.com/" in url:
        return url.split("github.com/", 1)[1]
    raise SystemExit(f"无法从 origin 解析仓库: {url}")


def request(method: str, path: str, token: str, payload=None, raw=None, content_type="application/json"):
    url = API + path
    data = None
    headers = {
        "Authorization": f"token {token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "axtroxx-release",
    }
    if raw is not None:
        data = raw
        headers["Content-Type"] = content_type
    elif payload is not None:
        data = json.dumps(payload).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req) as resp:
            body = resp.read()
            return resp.status, (json.loads(body) if body else None)
    except urllib.error.HTTPError as e:
        body = e.read()
        try:
            parsed = json.loads(body)
        except Exception:
            parsed = body.decode(errors="replace")
        return e.code, parsed


def main() -> None:
    token = os.environ.get("GITHUB_TOKEN") or os.environ.get("GH_TOKEN")
    if not token:
        raise SystemExit("缺少 GITHUB_TOKEN / GH_TOKEN")
    tag = os.environ.get("TAG") or _version()
    name = os.environ.get("TITLE", "AxtroxxNova " + tag)
    repo = repo_slug()
    notes_path = os.path.join(ROOT, "dist", "release-notes.md")
    assets = [
        os.path.join(ROOT, "dist", "AxtroxxNova-%s.jar" % tag),
        os.path.join(ROOT, "dist", "CHANGELOG.md"),
    ]
    if not os.path.isfile(notes_path):
        raise SystemExit(f"缺少 {notes_path}")
    for a in assets:
        if not os.path.isfile(a):
            raise SystemExit(f"缺少 {a}")
    body = open(notes_path, encoding="utf-8").read()

    status, release = request("GET", f"/repos/{repo}/releases/tags/{urllib.parse.quote(tag)}", token)
    if status == 404:
        status, release = request("POST", f"/repos/{repo}/releases", token, payload={
            "tag_name": tag,
            "target_commitish": git("rev-parse", "HEAD"),
            "name": name,
            "body": body,
            "draft": False,
            "prerelease": False,
        })
        if status not in (200, 201):
            raise SystemExit(f"创建 Release 失败: {status} {release}")
    elif status == 200:
        status, release = request("PATCH", f"/repos/{repo}/releases/{release['id']}", token, payload={
            "name": name,
            "body": body,
        })
        if status != 200:
            raise SystemExit(f"更新 Release 失败: {status} {release}")
    else:
        raise SystemExit(f"查询 Release 失败: {status} {release}")

    upload_url = release["upload_url"].split("{", 1)[0]
    existing = {a["name"]: a["id"] for a in release.get("assets", [])}
    for path in assets:
        fname = os.path.basename(path)
        if fname in existing:
            request("DELETE", f"/repos/{repo}/releases/assets/{existing[fname]}", token)
        with open(path, "rb") as f:
            raw = f.read()
        # 走 upload_url（uploads.github.com），内容类型固定为二进制
        url = upload_url + "?name=" + urllib.parse.quote(fname)
        req = urllib.request.Request(url, data=raw, method="POST", headers={
            "Authorization": f"token {token}",
            "Content-Type": "application/octet-stream",
            "User-Agent": "axtroxx-release",
        })
        with urllib.request.urlopen(req) as resp:
            if resp.status not in (200, 201):
                raise SystemExit(f"上传 {fname} 失败: {resp.status}")
        print(f"uploaded {fname}")
    print(f"Release {tag} 已同步: https://github.com/{repo}/releases/tag/{tag}")


if __name__ == "__main__":
    main()
