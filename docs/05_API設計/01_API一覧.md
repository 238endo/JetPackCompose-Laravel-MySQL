# MiniWMS API一覧

## 在庫を変更する

| 画面 | ID | 送信先 | 機能 |
| --- | --- | --- | --- |
| **SC006 入庫** | API010 | `POST /api/receivings` | F006 |
| SC007 出庫 | API014 | `POST /api/shippings` | F007 |
| SC008 在庫移動 | API015 | `POST /api/transfers` | F008 |
| SC016 入庫数量訂正（管理者） | API016 | `POST /api/corrections` | F016 |

[入庫で送るデータと戻り値を見る](02_API仕様書.md)

通信が切れたら、操作した本人が **API011** `GET /api/operations/{operation_id}` で結果を確認する。

## 検索・照会・管理

| 操作 | ID | 送信先 | 機能 |
| --- | --- | --- | --- |
| 在庫照会 | API009 | `GET /api/inventories` | F005 |
| 入庫・在庫照会・履歴照会の選択候補 | API017 | `GET /api/inventory-options` | F005・F006・F009 |
| 在庫履歴 | API012 | `GET /api/transactions` | F009 |
| 履歴詳細 | API013 | `GET /api/transactions/{id}` | F009・F016 |
| 商品検索・バーコード照合 | API003 | `GET /api/products` | F003・F010 |
| 商品登録（管理者） | API004 | `POST /api/products` | F003 |
| 商品編集（管理者） | API005 | `PATCH /api/products/{id}` | F003 |
| 棚検索 | API006 | `GET /api/locations` | F004 |
| 棚登録（管理者） | API007 | `POST /api/locations` | F004 |
| 棚編集（管理者） | API008 | `PATCH /api/locations/{id}` | F004 |
| ログイン・メニュー表示 | API001 | `POST /api/login` | F001・F002 |
| ログアウト | API002 | `POST /api/logout` | F001 |

ログイン後は作業者と管理者が利用できる。API017 は両方の権限で利用でき、商品・棚のコードと名前だけを返す。マスタ管理用の一覧と部分一致検索は管理者向けとする。

[API仕様書](02_API仕様書.md) ｜ [機能要件書](../02_要件定義/02_機能要件書.md) ｜ [テーブル定義書](../04_DB設計/03_テーブル定義書.md)
