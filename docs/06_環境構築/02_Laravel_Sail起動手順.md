# Laravel Sailの環境構築ハンズオン

WindowsのVS CodeでPowerShellを使います。プロジェクト直下でLaravelを作成し、Sailの設定ができたら `backend` からDocker Composeを操作します。

各コマンドで何が作られるかと、`backend/` の中身は[Laravelの作成とフォルダ構成](03_Laravelの作成とフォルダ構成.md)にまとめています。

## 1. 道具を確認する

Docker Desktopを起動してから、VS Codeの「ターミナル」→「新しいターミナル」を開きます。

```powershell
Set-Location C:\Projects\JetPackCompose-Laravel-MySQL  # プロジェクトのフォルダに移動する
php -v                                               # PHPのバージョンを見る
composer --version                                   # PHPのライブラリを管理するComposerが使えるか確認する
docker version                                       # Dockerが動いているかをServer欄で確認する
docker compose version                               # コンテナをまとめて操作するComposeが使えるか確認する
```

PHP 8.5、Composer、Dockerの `Server` 欄、Composeのバージョンを確認します。このPCではLaravelの作成にXAMPPのPHP CLIを使えます。XAMPPのコントロールパネルでApacheやMariaDBを起動する必要はありません。

## 2. Laravelを作る

```powershell
composer create-project laravel/laravel backend "^13.0" --no-interaction --no-scripts  # Laravel 13のひな形をbackendに作る
Set-Location backend                  # 作ったLaravelのフォルダに移動する
Copy-Item .env.example .env            # 設定の見本を、Laravelが読み込む.envにコピーする
php artisan --version                 # Laravelのコマンドが動くこととバージョンを確認する
```

`Laravel Framework 13.x` と表示されれば成功です。自動セットアップはスキップし、アプリキーとMySQLは後の手順で設定します。

## 3. Sailに設定を作らせる

```powershell
composer require laravel/sail --dev             # 開発用のパッケージとしてSailを追加する
php artisan sail:install --with=mysql --php=8.5 # PHP 8.5とMySQLを使うDocker設定を作る
Get-Item compose.yaml                          # 設定ファイルができたことを確認する
```

`backend/compose.yaml` を開き、`laravel.test`（PHPとLaravel）と `mysql`（DB）があることを確認します。

## 4. 接続先を設定する

`backend/.env` で以下を設定します。同じ名前の行があれば置き換え、なければ追記します。

```dotenv
APP_NAME=MiniWMS
APP_URL=http://localhost:18080
APP_PORT=18080
FORWARD_DB_PORT=3307
WWWUSER=1000
WWWGROUP=1000
DB_CONNECTION=mysql
DB_HOST=mysql
DB_PORT=3306
DB_DATABASE=miniwms
DB_USERNAME=sail
DB_PASSWORD=ここを自分で決めたローカル用パスワードに置換
SESSION_DRIVER=file
CACHE_STORE=file
QUEUE_CONNECTION=sync
```

`DB_PASSWORD` はランダムな英数字を選び、最初の起動前に保存します。18080はWindowsからLaravelに接続するポート。3307はWindowsからMySQLに接続するポートで、LaravelはDocker内部の `mysql:3306` に接続します。

初回はテーブルを作る前にLaravelの画面表示とMySQLへの接続を確認するため、次の値を使います。

| 設定 | 今回この値にする理由 |
| --- | --- |
| `SESSION_DRIVER=file` | Web画面がリクエストをまたいで使うセッション情報をファイルに保存する。MySQLに `sessions` テーブルがなくても、Laravelの初期画面を開ける。 |
| `CACHE_STORE=file` | Laravelが一時的に再利用する値をファイルに保存する。キャッシュを使う処理も、MySQLに `cache` テーブルを作る前に試せる。 |
| `QUEUE_CONNECTION=sync` | キューに渡した処理を、その場で実行する。初期検証では `jobs` テーブルや、待機中の処理を実行する別プロセス（ワーカー）の準備が省ける。 |

商品や在庫などの業務データには、上で指定したMySQL接続を使います。

`backend/compose.yaml` のポート公開をこのPCに限定します。`laravel.test` と `mysql` の `ports` をそれぞれ以下の1行に置き換えます。Laravel APIの起動にはViteのポートは不要です。

```yaml
# laravel.test の ports
- '127.0.0.1:${APP_PORT:-18080}:80'

# mysql の ports
- '127.0.0.1:${FORWARD_DB_PORT:-3307}:3306'
```

## 5. 起動して確認する

```powershell
docker compose up -d --build --wait
docker compose ps
docker compose exec laravel.test php artisan key:generate  # Laravelのアプリキーを作り、.envに保存する
```

`docker compose exec laravel.test` は起動中のLaravelコンテナを指定し、その中で `php artisan key:generate` を実行します。生成したキーは `backend/.env` の `APP_KEY` に入り、LaravelがCookieなどを暗号化するために使います。通常は最初の1回だけ実行します。

初回のビルドは数分かかります。MySQLが `healthy` と表示されたら、[Laravelの初期画面](http://localhost:18080) を開きます。次にLaravelのコンテナからMySQLへの接続を確認します。

```powershell
docker compose exec laravel.test php artisan db:show --database=mysql
```

Databaseに `miniwms` が表示されたら完了です。商品などのテーブルは、後続のマイグレーションで作成します。

再開は `docker compose up -d --wait`、停止は `docker compose stop`。どちらも `backend` で実行します。
