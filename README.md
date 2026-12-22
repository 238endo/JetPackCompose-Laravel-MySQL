# MiniWMS

Kotlin・Jetpack ComposeとLaravel・MySQLで作る倉庫管理システムです。

## 別のPCで開発を始める（Windows / PowerShell）

Docker Desktopを起動し、Git・PHP 8.5・Composerが使えることを確認します。PHPとComposerはLaravelの依存関係を取得するときに使い、Laravel本体とMySQLはSailのコンテナで動かします。

### 1. コードと依存関係を取得する

PCごとに別の作業を並行して進める場合は、作業ごとにブランチ名を変えます。

```powershell
git clone https://github.com/238endo/JetPackCompose-Laravel-MySQL.git MiniWMS
Set-Location MiniWMS
git switch -c feature/my-task
Set-Location backend
composer install
Copy-Item .env.example .env
```

`composer install` は `composer.lock` に記録されたバージョンをインストールします。LaravelとSailの設定はリポジトリから取得できます。`.env` のコピーは、このPCで初めて設定するときに実行します。

### 2. このPCの接続設定を入れる

`backend/.env` を開き、同じ名前の行を置き換え、見当たらない行は追記します。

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
DB_PASSWORD=
SESSION_DRIVER=file
CACHE_STORE=file
QUEUE_CONNECTION=sync
```

初回起動前に `DB_PASSWORD` にこのPC用のランダムな英数字を設定します。Laravelの18080番が使用中なら、`APP_PORT` と `APP_URL` を同じ空きポート（例は18081番）に変更します。MySQLの3307番が使用中なら `FORWARD_DB_PORT` を変更します。Laravelはコンテナ間で `mysql:3306` に接続します。

### 3. 起動と接続を確認する

```powershell
docker compose up -d --build --wait
docker compose ps
docker compose exec laravel.test php artisan key:generate
docker compose exec laravel.test php artisan db:show --database=mysql
```

`key:generate` は `APP_KEY` を作る初回のみの操作です。ブラウザで `APP_URL` を開いてLaravelの初期画面が出て、`db:show` でデータベース `miniwms` が表示されれば準備完了です。

作業後は `backend` で `docker compose stop`、再開時は `docker compose up -d --wait` を実行します。MySQLのデータは各PCのDockerボリュームに保存され、Gitを通じた共有はコードと設定のひな形が対象です。

## Gitに保存するファイル

`docs/`、Laravelのソース、`backend/compose.yaml`、`backend/composer.json`、`backend/composer.lock`、`backend/.env.example` を共有します。パスワードやアプリキーが入った `backend/.env` と、再取得できる `backend/vendor/` は `backend/.gitignore` の対象です。

[最初から構築するハンズオン手順](docs/06_環境構築/02_Laravel_Sail起動手順.md)
