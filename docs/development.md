# 開発

## 構成

| 場所 | 内容 |
|---|---|
| `src/main/java/com/jagrosh/vortex/` | Botの本体（Java 21、JDA 6） |
| `…/commands/` | スラッシュコマンド。1コマンド1クラス |
| `…/automod/` | AutoModのルールと、ストライクによる処罰 |
| `…/moderation/`、`…/config/` | 処罰と設定の処理。コマンドとWebの両方から呼ぶ |
| `…/custommessage/` | イベントごとに送るメッセージの変数、検証、送信 |
| `…/forum/` | フォーラムの投稿の対応管理。設定の検証、ステータスの変更、操作パネル |
| `…/level/` | チャットで上がるレベル。計算式、設定の検証、チャットの集計、通知とロールの付与 |
| `…/channelexport/` | チャンネルのエクスポート。メッセージの取得、添付ファイルの保存、HTMLとJSONの書き出し、保存期間の管理 |
| `…/logging/` | モデレーションログと各種ログ |
| `…/database/` | H2のデータベースの読み書き |
| `…/web/` | 設定画面のHTTPサーバー（Javalin）とDiscordログイン |
| `…/i18n/` | 文言の取り出し |
| `src/main/resources/messages_*.properties` | Botが返す文（日本語と英語） |
| `src/main/resources/command_descriptions_ja.properties` | コマンドの説明の日本語訳 |
| `web/` | 設定画面（React、Vite、TypeScript） |
| `lists/` | AutoModが使うドメインとコピペの一覧 |
| `docs/` | ドキュメント（Markdown、VitePress） |

## ビルドとテスト

```sh
mvn test                 # テスト
mvn package              # target/Vortex-2.4-jar-with-dependencies.jar を作る
cd web && npm ci && npm run build   # 設定画面を web/dist に作る
docker build -t vortex . # 上の全部を含むイメージを作る
```

設定画面の開発中は、`web/`で`npm run dev`を実行します。APIは`localhost:8080`のBotへ中継されます。

## ドキュメント

`docs/`のMarkdownは、GitHubでそのまま読めるほか、[VitePress](https://vitepress.dev/)の標準テーマでサイトにできます。

```sh
cd docs && npm ci
npm run dev      # 手元で開く
npm run build    # docs/.vitepress/dist に作る
```

Botのコンテナは、このサイトを設定画面と同じ場所の`/docs/`で配ります（`Dockerfile`が`web/dist/docs`へ写します）。

## コマンドの追加

1. `commands/`の下に、`ModeratorCommand`（対応する権限またはモデレーターロールが必要）、`AdminCommand`（「サーバー管理」が必要）、`PublicCommand`（全員が使用可能）のいずれかを継承したクラスを作成します。
2. `data()`でコマンドの名前と引数を、`execute()`で処理を書きます。
3. `Vortex.commands()`に追加します。
4. 応答の文を`messages_en.properties`と`messages_ja.properties`に、説明の日本語訳を`command_descriptions_ja.properties`に追加します。`docs/commands.md`にも同じ説明を記載します。

コマンドの定義は、Botの起動時にDiscordへ登録されます。

改行を含む文（カスタムメッセージの文面など）は、スラッシュコマンドの引数では受け取れないため、モーダル（入力欄の画面）で受け取ります。モーダルを開くコマンドは`ModalCommand`も実装し、モーダルのIDを「コマンド名:」で始めます。送信されたモーダルは、IDの先頭のコマンド名で振り分けられます。Botはモーダルを開いたことを覚えていないので、保存に要る値はIDに入れます（例: `CustomMessageModalId`）。

`CommandSizeTest`は、各コマンドの名前・説明・選択肢の文字数の合計が、Discordの上限（8,000文字）に収まることを検証します。

## 文言

Botが返す文は、コードに直接書かず、`messages_*.properties`に置きます。コードからは`Localizer`で取り出します。

```java
Localizer t = text(event);
event.reply(Replies.success(t.text("timezone.set", zone.getId()))).queue();
```

- `{0}`、`{1}`が、渡した値に置き換わります。
- 値の先頭に空白が要るときは、` `と書きます（プロパティファイルは、値の先頭の空白を捨てるためです）。
- モデレーションログの行頭の時刻とケース番号、`[ Reason ]`の見出し、監査ログに書く理由は、Botが読み戻すので訳しません。
- 言語を追加するときは、`Language`に値を追加し、`messages_<コード>.properties`を作成します。

`MessagesTest`は、キーと`{0}`などの差し込み位置が言語間で一致すること、コードが使用するキーがすべての言語にあること、すべてのコマンドに説明の日本語訳があることを検証します。

設定画面の文言は`web/src/i18n/ja.ts`と`en.ts`にあります。

## 依存ライブラリについて

データベースの読み書きに使う[EasySQL](https://github.com/jagrosh/EasySQL)は、Maven Centralに無く、JitPackから特定のコミットを取得しています。JitPackが使えないとビルドできません。
