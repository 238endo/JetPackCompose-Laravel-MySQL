# MiniWMS API仕様書

## 入庫する（SC006・API010）

「入庫を確定」を押すと、Androidが **`POST /api/receivings`** に送信します。

### 送る内容

水（P001）を棚 A-01 に30個入れる例です。端末が確定ごとに操作番号（`operation_id`）を発行します。

```json
{
  "operation_id": "8305e97b-a9ef-4d6d-a415-85f3d62da721",
  "product_code": "P001",
  "location_code": "A-01",
  "quantity": 30
}
```

### 戻ってくる結果

成功すると、棚の在庫が **100個 → 130個** に変わります。完了画面には `after` の130個を表示します。

<details>
<summary>実際の応答データを見る（HTTP 200）</summary>

```json
{
  "data": {
    "operation_id": "8305e97b-a9ef-4d6d-a415-85f3d62da721",
    "status": "succeeded",
    "changes": [
      {"transaction_id": 101, "location_code": "A-01", "before": 100, "after": 130}
    ]
  }
}
```

</details>

## ほかの操作・実装時の詳細

<details>
<summary>出庫・在庫移動・入庫数量訂正（API014〜016）</summary>

各APIに `operation_id`（UUID）と下表の必須項目を送ります。Laravelが送信先に応じて履歴用の処理区分を設定します。

| 操作 | 送信先 | 必須項目（操作番号に加えて送信） |
| --- | --- | --- |
| API010 入庫 | `POST /api/receivings` | product_code、location_code、quantity |
| API014 出庫 | `POST /api/shippings` | product_code、location_code、quantity |
| API015 在庫移動 | `POST /api/transfers` | product_code、from_location_code、to_location_code、quantity |
| API016 入庫数量訂正 | `POST /api/corrections` | original_transaction_id、corrected_quantity、correction_reason、expected_version |

- 入庫・出庫・移動の数量は1以上の整数。入庫は有効な商品に限り、初回は0個から加算。出庫・移動は指定棚の在庫が足りなければ拒否。
- 移動は異なる棚を指定し、履歴と応答の changes は移動元・移動先の順で2件。
- 管理者による訂正は0以上の整数で正しい入庫数を指定。過去の訂正を含む入庫数との差分を記録。理由は空白不可、255文字以内。差分0は拒否。API013の version を expected_version に指定し、値が変わったら409で再確認。
- 負の在庫は禁止。在庫・履歴・操作結果を一括確定。

</details>

<details>
<summary>通信が切れたとき（API011）</summary>

1. 操作した本人が `GET /api/operations/{operation_id}` で結果を確認。
2. 確定済みなら、保存した成功結果または拒否理由と元のHTTPステータスを返す。
3. 404や通信障害で結果が不明なら、元の送信先へ同じ操作番号・同じ内容で再送できる。

4つの更新APIで操作番号を共有し、在庫判定の前に重複を確認する。同じ番号で送信先や内容が違えば409、他人の操作は403。

</details>

<details>
<summary>ログイン・商品・棚・在庫照会（API001〜009・017）</summary>

表の「応答」は data の内容。商品は `id, product_code, product_name, barcode, is_enabled`、棚は `id, location_code, location_name` を返す。

| 操作 | 入力 | 応答 |
| --- | --- | --- |
| ログイン API001 | login_id、password | token と user（id、name、role）。Androidはroleでメニューを切り替える |
| ログアウト API002 | なし | 204、本文なし |
| 商品検索 API003 | 任意の q（名称・コード部分一致）、product_code または barcode（完全一致）から最大1つ | 商品の配列。該当なしは空配列 |
| 商品登録 API004 | product_code、product_name、barcode | 登録した商品。初期状態は有効 |
| 商品編集 API005 | 商品IDと、product_name・is_enabled の一方または両方 | 更新後の商品 |
| 棚検索 API006 | 任意の q（棚名・コード部分一致）または location_code（完全一致） | 棚の配列 |
| 棚登録 API007 | location_code、location_name | 登録した棚 |
| 棚編集 API008 | 棚IDと location_name | 更新後の棚 |
| 在庫照会 API009 | product_code、location_code の少なくとも一方 | items（商品コード・商品名・棚コード・棚名・quantity・version の配列）。商品指定時は対象範囲の total_quantity も返す |
| 入庫・在庫照会・履歴照会の選択候補 API017 | `receivable=true` を指定すると、入庫に使える有効な商品だけを返す | `products` と `locations`。それぞれ `code` と `name` を持つ配列。コード順に返す |

商品コード・バーコード・棚コードは各20文字、商品名は255文字、棚名は100文字まで。各コードとバーコードはそれぞれ一意。マスタ参照API（API003・API006）では、作業者は業務用の完全一致検索を利用できる。マスタ管理用の一覧・部分一致検索は管理者向けとする。

商品登録（API004）は管理者のみ。商品コードまたはバーコードが重複した場合、該当項目のメッセージを HTTP `422` の `errors` に返す。入力チェック後に別の登録が先に確定し、MySQLの一意制約で拒否された場合も同じ応答を返す。

選択候補（API017）は作業者と管理者が利用できる。在庫・履歴照会では使用停止の商品も候補に含める。Androidではコードと名前で候補を絞り込み、選択したコードを入庫の入力値または照会の検索条件に渡す。

API009は未登録の商品・棚なら404。登録済みなら0個の在庫行も返す。該当行がまだない場合は空配列とし、商品指定時の合計は0。両コード指定で入出庫前の棚在庫を確認できる。

</details>

<details>
<summary>履歴一覧・詳細（API012・013）</summary>

- API012は product_code、location_code、from、to、operation_type で絞り込める。すべて任意。期間は開始日時を含み終了日時を除く。新しい順に履歴の配列を返す。
- 各履歴は id、operation_id、operation_type、created_at、user（id、name）、product_code、product_name、location_code、quantity_change を含む。
- API013はさらに関連履歴IDの配列 related_transaction_ids と訂正理由 correction_reason を返す。移動の相手側、元の入庫、関連する訂正をたどれる。元の入庫では過去の訂正を反映した effective_quantity、棚の現在庫 quantity、更新回数 version も返す。訂正画面はこの version を expected_version として送る。

</details>

<details>
<summary>認証ヘッダー・通信形式・エラーコード</summary>

- GETはクエリ、POST・PATCHはJSONで入力する。ログイン後は `Authorization: Bearer <token>` を送る。APIが作業者と権限を判定する。
- 成功は200、商品・棚の新規登録は201、ログアウトは204（本文なし）。応答は `{"data": ...}`。日時はUTCのISO 8601形式。コードとバーコードは先頭の0を保持する文字列。
- 失敗例は `{"error":{"code":"INSUFFICIENT_STOCK","message":"在庫が不足しています"}}`。401は認証失敗・期限切れ、403は権限不足、404は対象なし、409は重複・在庫不足・競合、422は入力不備。

</details>

[API一覧に戻る](01_API一覧.md)
