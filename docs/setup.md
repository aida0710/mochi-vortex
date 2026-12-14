# 導入

## 必要なもの

- Docker（Docker Compose）。使用しない場合は、Java 21とMaven。設定画面をビルドする場合は、さらにNode.js 24
- DiscordのBot

## Botの作成

1. [Discord Developer Portal](https://discord.com/developers/applications)で「New Application」をクリックし、アプリケーションを作成します。
2. 「Bot」ページで「Reset Token」をクリックし、トークンを控えます。トークンは第三者に公開しないでください。
3. 同じページの「Privileged Gateway Intents」で、「Server Members Intent」と「Message Content Intent」を有効にします。無効の場合、Botは起動に失敗します。
4. 「General Information」ページのApplication IDを控えます。

## サーバーへの招待

次のURLの`CLIENT_ID`をApplication IDに置き換えて、ブラウザで開きます。

```
https://discord.com/oauth2/authorize?client_id=CLIENT_ID&scope=bot+applications.commands&permissions=8
```

`permissions=8`は「管理者」です。権限を限定する場合は、少なくとも次の権限を付与してください。

- メンバーをキック、メンバーをBAN、メンバーをタイムアウト
- ロールの管理、ニックネームの管理、チャンネルの管理、サーバーの管理
- メッセージの管理、メッセージ履歴を読む、メッセージを送信、埋め込みリンク、ファイルを添付
- 監査ログを表示
- メンバーを移動（`/voicemove`と`/voicekick`を使う場合）
- 権限の管理、公開スレッドの作成、非公開スレッドの作成、スレッドでメッセージを送信、リアクションの追加（`/lockdown`を使う場合）

Botのロールは、処罰の対象にするロールより上に配置してください。Botは、自身の最上位ロールより上位のロールを持つユーザーを処罰できません。

## Dockerでの起動

リポジトリを取得し、`.env`を作成します。

```sh
DISCORD_BOT_TOKEN=Botのトークン
```

```sh
docker compose up -d
docker compose logs -f
```

ログに`Registered 48 slash commands`のような行が出力されれば、起動は完了です。データベース、ログ、アバターの画像は、Dockerのボリューム（`vortex-data`、`vortex-logs`、`vortex-avatars`）に保存されます。

## サーバーへのデプロイ

リポジトリを取得せずにデプロイできます。必要なファイルは、`deploy/compose.yaml`と、設定を記載した`.env`の2つです。ソースは、ビルド時にGitHubから取得します。

```sh
mkdir mochi-vortex && cd mochi-vortex
curl -fsSLO https://raw.githubusercontent.com/aida0710/mochi-vortex/master/deploy/compose.yaml
curl -fsSL -o .env https://raw.githubusercontent.com/aida0710/mochi-vortex/master/deploy/.env.example
chmod 600 .env
# .env にトークンなどを記載
docker compose up -d --build
```

| 操作 | コマンド |
|---|---|
| デプロイ・更新 | `docker compose up -d --build` |
| ログの表示 | `docker compose logs -f` |
| 停止（データは保持） | `docker compose down` |
| 削除（設定・ストライク・バックアップも削除） | `docker compose down --volumes --rmi local` |

Bot、Webの設定画面、認証ページ、このドキュメント（`/docs/`）は、1つのコンテナで動作します。

HTTPSを終端するリバースプロキシが別のマシンにある場合は、`.env`の`VORTEX_BIND`にこのマシンの内部ネットワーク（VPNなど）のアドレスを、`VORTEX_PORT`に公開するポートを指定します。インターネットから直接アクセスできるアドレスは指定しないでください。リバースプロキシの設定は、[Webの設定画面](web.md)を参照してください。

バージョンを固定するには、`.env`の`VORTEX_VERSION`にブランチ名またはタグ名を指定します。

## Dockerを使用しない起動

```sh
mvn package
java -jar target/Vortex-2.4-jar-with-dependencies.jar
```

リポジトリの`lists/`と`images/`があるディレクトリで起動してください。設定は、環境変数または起動するディレクトリの`application.conf`で指定します。

```hocon
bot-token = "Botのトークン"
```

## 設定項目

| `application.conf`のキー | 環境変数 | 既定 | 内容 |
|---|---|---|---|
| `bot-token` | `DISCORD_BOT_TOKEN` | なし | Botのトークン。必須 |
| `default-language` | `VORTEX_DEFAULT_LANGUAGE` | `ja` | Botの既定の言語（`ja`または`en`）。サーバーごとに`/language`で変更できる |
| `database.host` | なし | `./data/vortex-db` | H2のデータベースのファイル（拡張子なし） |
| `url-resolver.active` | なし | `false` | 短縮URLを展開する機能 |
| `web.enabled` | `VORTEX_WEB_ENABLED` | `false` | [Webの設定画面](web.md)の有効・無効 |
| `web.port` | `VORTEX_WEB_PORT` | `8080` | 設定画面のポート |
| `web.public-url` | `VORTEX_WEB_PUBLIC_URL` | `http://localhost:8080` | ユーザーがブラウザで開くURL |
| `web.discord-client-id` | `DISCORD_APPLICATION_ID` | なし | Application ID |
| `web.discord-client-secret` | `DISCORD_CLIENT_SECRET` | なし | Developer Portalの「OAuth2」ページのClient Secret |
| `web.trusted-proxies` | `VORTEX_WEB_TRUSTED_PROXIES` | `0`（`compose.yaml`では`1`） | 前段のリバースプロキシの段数。[認証ページ](web.md)でIPアドレスの取得に使用 |

すべての設定項目は、[`reference.conf`](https://github.com/aida0710/mochi-vortex/blob/master/src/main/resources/reference.conf)を参照してください。

## AutoModのリスト

`lists/`には、AutoModが使用するリストがあります。編集後、サーバーの管理者が`/reload`を実行すると反映されます。

- `referral_domains.txt`: リファラルリンク・詐欺サイトとして扱うドメイン
- `copypastas.txt`: コピペとして検出する文章
- `safe_domains.txt`: 短縮URLの展開の対象外とするドメイン

`referral_domains.txt`と`copypastas.txt`は本家から引き継いだもので、2021年頃の内容です。詐欺リンクの対策には、Discord標準のAutoModの併用を推奨します。

## 更新

```sh
git pull
docker compose up -d --build
```

データベースに不足している列は、起動時に自動で追加されます。

## バックアップ

設定とストライクは、H2のデータベースファイル（`data/vortex-db.mv.db`）に保存されています。Botを停止してからコピーしてください。

```sh
docker compose stop
docker run --rm -v vortex_vortex-data:/data -v "$PWD":/backup busybox cp /data/vortex-db.mv.db /backup/
docker compose start
```

ボリューム名の接頭辞（`vortex_`）は、Composeのプロジェクト名（既定ではディレクトリ名）によって異なります。`docker volume ls`で確認してください。

サーバーごとの設定は、`/export`でJSONファイルとしてエクスポートできます。

`/backup`で作成したサーバー構成のバックアップは、同じボリュームの`data/backups/`に保存されます。認証記録のハッシュに使用する鍵は`data/verification.key`です。鍵を失うと、既存の認証記録と照合できなくなります。
