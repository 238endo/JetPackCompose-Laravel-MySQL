# Laravel 13の作成とフォルダ構成

MiniWMSでは、Laravel一式をプロジェクト直下の `backend/` に作ります。`docs/` はMiniWMSの設計書や手順書を置く場所です。

## Laravel一式を作る

プロジェクト直下のPowerShellで、新規作成するときに実行します。このリポジトリを取得すると `backend/` はすでに入っています。その場合は[既存プロジェクトの起動手順](../../README.md)を参照してください。

```powershell
composer create-project laravel/laravel backend "^13.0" --no-interaction --no-scripts
Set-Location backend
Copy-Item .env.example .env
```

- `composer create-project` は、`laravel/laravel` のひな形と必要なPHPパッケージを `backend/` に配置します。`"^13.0"` はLaravel 13系を指定します。
- `--no-interaction` は途中の質問を省きます。`--no-scripts` は作成後の自動セットアップをスキップします。
- `Set-Location backend` で作ったフォルダに移動し、`Copy-Item` で設定の見本から `.env` を作ります。

## Sailの設定を作る

`backend/` のPowerShellで実行します。

```powershell
composer require laravel/sail --dev
php artisan sail:install --with=mysql --php=8.5
```

- 1行目は、開発用の依存パッケージとしてLaravel Sailを追加します。
- 2行目は、PHP 8.5とMySQLを使う `compose.yaml` を作り、`.env` の接続設定を更新します。
- 起動時は `docker compose up -d --wait` を使います。初回のポートやパスワードの設定は[ハンズオン手順](02_Laravel_Sail起動手順.md)を参照してください。

[Laravel公式のSail導入手順](https://laravel.com/docs/13.x/sail#installation-and-setup)

## Laravelを作るとできるフォルダ

以下は `backend/` の中のパスです。

| フォルダ | 何を置くか |
| --- | --- |
| `app/` | アプリの処理を書く。今は `app/Models/Product.php` で商品を扱い、`app/Http/Controllers/ProductController.php` で商品一覧の応答を作る。 |
| `bootstrap/` | Laravelの起動時に読み込まれる設定。たとえば `app.php` でルートファイルを登録する。 |
| `config/` | DB、認証、ログなどのLaravelの設定。 |
| `database/` | DBに関するコード。`migrations/` はテーブルの設計変更、`seeders/` は初期データの登録、`factories/` はテストデータのひな形を置く。 |
| `public/` | Webからアクセスできる入口。Laravelへのリクエストは、ここにある `index.php` から処理される。 |
| `resources/` | Laravel側のWeb画面のテンプレート（`views/`）やCSS、JavaScriptのソース。AndroidのCompose画面はAndroidプロジェクト側に置く。 |
| `routes/` | URLと実行する処理の対応を書く。`web.php` はWeb用、`console.php` はコンソール用。`api.php` は後からAPI用に追加する。 |
| `storage/` | 実行中に作られるログ、キャッシュ、ファイルに保存するセッション情報など。 |
| `tests/` | 自動テストを置く。`Feature/` はAPIなどの機能、`Unit/` は個々の処理を確認するテストが中心。 |
| `vendor/` | Composerが取得したLaravel本体やSailなどのライブラリ。更新はComposerを通じて行う。 |

[Laravel公式のディレクトリ構成](https://laravel.com/docs/13.x/structure)

## フォルダと設定ファイルの見分け方

1. `composer create-project` で、アプリのひな形と依存パッケージがそろいます。
2. `php artisan sail:install` で、開発用コンテナの設定ファイル `compose.yaml` ができます。
3. `php artisan install:api` で、APIのURLを書く `routes/api.php` が追加されます。

MiniWMSで商品一覧を作るときは、`routes/api.php` でURLを登録し、`app/Http/Controllers/` で応答を作り、`app/Models/` のモデルを通してDBから商品を読み取ります。

[Laravel公式のAPIルート](https://laravel.com/docs/13.x/routing#api-routes)
