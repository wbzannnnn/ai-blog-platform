"""Run the packaged application with disposable, loopback-only MySQL and no paid AI calls."""
import concurrent.futures
import contextlib
import json
import os
from pathlib import Path
import secrets
import shutil
import socket
import subprocess
import tempfile
import time
from urllib.error import HTTPError
import urllib.request as net


def available_port():
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        return sock.getsockname()[1]


def wait_ready(proc, port):
    for _ in range(240):
        if proc.poll() is not None:
            raise RuntimeError(f"Process exited before listening on {port}")
        try:
            with socket.create_connection(("127.0.0.1", port), timeout=0.5):
                return
        except OSError:
            time.sleep(0.25)
    raise TimeoutError(port)


@contextlib.contextmanager
def temporary_workspace():
    # Windows can briefly retain MySQL file handles after shutdown.
    folder = tempfile.TemporaryDirectory(prefix="blog-verify-")
    try:
        yield folder.name
    finally:
        for attempt in range(15):
            try:
                folder.cleanup()
                break
            except PermissionError:
                if attempt == 14:
                    raise
                time.sleep(0.4)


@contextlib.contextmanager
def isolated_services():
    for binary in ("mysqld", "mysql", "mysqladmin", "java"):
        if not shutil.which(binary):
            raise RuntimeError(f"Missing executable: {binary}")
    root = Path(__file__).resolve().parents[1]
    jar, = (root / "backend/target").glob("*.jar")
    with temporary_workspace() as folder:
        data = Path(folder) / "data"
        db_port, port = available_port(), available_port()
        while port == db_port:
            port = available_port()
        client = ["--no-defaults", "-h127.0.0.1", f"-P{db_port}", "-uroot"]
        server = ["mysqld", "--no-defaults", f"--datadir={data}"]
        subprocess.run([*server, "--initialize-insecure"], cwd=folder, check=True, timeout=90)
        db = subprocess.Popen([*server, f"--port={db_port}", "--bind-address=127.0.0.1",
                               "--mysqlx=OFF", "--secure-file-priv=NULL"], cwd=folder)
        app = None
        ready = False
        try:
            wait_ready(db, db_port)
            instance = subprocess.check_output(["mysql", *client, "-Nse", "SELECT @@datadir"], text=True)
            if not Path(instance.strip()).samefile(data):
                raise RuntimeError("Unexpected MySQL data directory")
            ready = True
            subprocess.run(["mysql", *client, "-e", "CREATE DATABASE blog_check CHARACTER SET utf8mb4"], check=True)

            def sql(statement):
                subprocess.run(["mysql", *client, "blog_check", "-e", statement], check=True)

            env = {k: v for k, v in os.environ.items() if not k.upper().startswith(("SPRING_", "DB_", "JWT_", "DASHSCOPE_", "JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "UPLOAD_DIR"))}
            env.update(JWT_SECRET=secrets.token_hex(48), DASHSCOPE_API_KEY="offline",
                       DB_URL=f"jdbc:mysql://127.0.0.1:{db_port}/blog_check?serverTimezone=Asia/Shanghai&useSSL=false",
                       DB_USERNAME="root", DB_PASSWORD="", PORT=str(port), SERVER_ADDRESS="127.0.0.1")
            app = subprocess.Popen(["java", "-jar", str(jar)], env=env, cwd=folder)
            wait_ready(app, port)
            yield f"http://127.0.0.1:{port}", sql
        finally:
            if app is not None and app.poll() is None:
                app.terminate()
                app.wait(timeout=15)
            if ready and db.poll() is None:
                subprocess.run(["mysqladmin", *client, "shutdown"], timeout=20, check=False)
                try:
                    db.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    pass
            if db.poll() is None:
                db.terminate()
            db.wait(timeout=20)


def verify(base, sql):

    def req(method, url, token='', data=None, expect=200):
        headers = {'Content-Type': 'application/json'}
        if token:
            headers['Authorization'] = 'Bearer ' + token
        request = net.Request(base + url, json.dumps(data).encode() if data is not None else None, headers, method=method)
        try:
            result = net.urlopen(request, timeout=12)
        except HTTPError as ex:
            result = ex
        raw = result.read()
        result.close()
        assert result.status == expect, (url, expect, result.status)
        return json.loads(raw).get('data')

    suffix = secrets.token_hex(4)

    def user(name):
        body = {'username': name + suffix, 'password': secrets.token_hex(10), 'nickname': name, 'email': name + suffix + '@example.com'}
        account = req('POST', '/auth/register', data=body)
        return (account['id'], req('POST', '/auth/login', data=body)['token'])

    a, author = user('writer')
    b, other = user('second')
    m, admin = user('editor')
    sql(f"UPDATE t_users SET role='ADMIN' WHERE id={int(m)}")
    req('GET', '/auth/me', expect=401)
    req('GET', '/admin/posts/pending', author, expect=403)
    assert req('GET', '/auth/me', admin)['role'] == 'ADMIN'
    assert req('PUT', '/user/profile', author, {'nickname': 'Changed'})['nickname'] == 'Changed'
    req('POST', '/agent/chat', data={'question': 'count'}, expect=401)
    print('auth ok')

    body = {'title': 'Article ' + suffix, 'content': '', 'status': 'DRAFT', 'tags': ['Vue', 'vue', ' Java ', 'Java'], 'isAiGenerated': True}
    draft = req('POST', '/posts', author, body)
    assert len(draft['tags']) == 2 and draft['isAiGenerated']
    i = draft['id']
    priv = '/posts/my/' + str(i)
    public = '/posts/public/' + str(i)
    edit = '/posts/' + str(i)
    check = '/admin/posts/' + str(i)
    req('GET', public, expect=404)
    req('GET', priv, other, expect=404)
    req('GET', '/comments/post/' + str(i), expect=404)
    assert req('GET', priv, author)['status'] == 'DRAFT'
    assert req('GET', '/posts/my', author)['totalElements'] == 1
    assert not any((x['id'] == i for x in req('GET', '/admin/posts/pending', admin)['content']))
    body.update(updatedAt=draft['updatedAt'], status='PENDING_REVIEW')
    req('PUT', edit, author, body, 400)
    body['content'] = '正文'
    pending = req('PUT', edit, author, body)
    assert pending['status'] == 'PENDING_REVIEW'
    req('PUT', edit, author, body, 409)
    assert req('GET', '/admin/posts/pending', admin)['content'][0]['id'] == i
    reason = {'reason': 'clarify'}
    reject = req('POST', check + '/reject?version=' + str(pending['updatedAt']), admin, reason)
    assert reject['moderationResult'] == 'clarify' and reject['status'] == 'DRAFT'
    body.update(status='PUBLISHED', updatedAt=reject['updatedAt'])
    again = req('PUT', edit, author, body)
    req('POST', check + '/approve?version=' + str(pending['updatedAt']), admin, expect=409)
    publish = check + '/approve?version=' + str(again['updatedAt'])
    req('POST', publish, admin)
    req('POST', publish, admin, expect=409)
    assert req('GET', public)['author'].get('email') == None
    print('post workflow ok')

    assert req('GET', '/agent/overview')['publishedCount'] == 1
    assert req('GET', '/agent/overview')['articles'][0]['id'] == i
    assert req('GET', '/agent/overview?page=1')['articles'] == []
    assert req('POST', '/ai/chat', admin, {'message': '待审核文章'})['response']
    assert req('POST', '/agent/chat', author, {'question': '文章总数'})['intent'] == 'count'
    req('POST', '/ai/chat', author, {'message': '待审核'}, 403)
    req('GET', '/posts/public/list?size=0', expect=400)
    req('GET', '/posts/public/list?page=-1', expect=400)
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        list(pool.map(lambda _: req('POST', '/likes/post/' + str(i), author), range(5)))
    assert req('GET', public)['likeCount'] == 1
    comment = req('POST', '/comments', author, {'postId': i, 'content': 'hello'})
    reply = req('POST', '/comments', other, {'postId': i, 'content': 'hi', 'parentId': comment['id']})
    assert req('GET', '/comments/post/' + str(i))[0]['replies'][0]['id'] == reply['id']
    assert req('GET', public)['commentCount'] == 2
    found = req('GET', '/posts/public/search?keyword=' + suffix)['content'][0]
    assert found['commentCount'] == 2 and len(found['tags']) == 2
    assert req('GET', '/analytics/overview')['totalComments'] >= 2
    stats = req('GET', '/analytics/tag-trends?tagId=' + str(found['tags'][0]['id']))
    assert stats['trend']['topArticles']
    assert stats['trend']['current'][-1]['commentCount'] == 2
    assert not stats['trend']['previous']
    assert stats['trend']['topArticles'][0]['commentCount'] == 2
    req('DELETE', '/comments/' + str(comment['id']), author)
    assert req('GET', public)['commentCount'] == 0
    print('interactions and analytics ok')

    assert req('GET', '/analytics/overview')['totalComments'] == 0
    assert req('POST', '/agent/chat', author, {'question': 'Java', 'conversationId': 'a'})['sources']
    assert req('POST', '/agent/chat', author, {'question': 'Vue', 'conversationId': 'a'})['sources']
    assert req('POST', '/agent/chat', author, {'question': 'doesnotexist', 'conversationId': 'a'})['sources'] == []
    assert req('GET', '/admin/users', admin)['totalElements'] == 3
    req('POST', '/ai/generate', author, {'topic': 'test'}, 503)
    req('PUT', '/admin/users/' + str(b), admin, {'enabled': False})
    req('GET', '/auth/me', other, expect=401)
    req('DELETE', '/admin/users/' + str(m), admin, expect=409)
    print('search, offline fallback and disable ok')
if __name__ == '__main__':
    if not __debug__:
        raise RuntimeError('Run without -O to enable assertions')
    with isolated_services() as services:
        verify(*services)
