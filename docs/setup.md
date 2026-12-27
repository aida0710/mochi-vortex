# 導入

導入方法は2つあります。

- [公開中のBotの使用](#公開中のbotの使用): URLを開き、Botをサーバーに追加します。
- [セルフホスト](#セルフホスト): Botを作成し、自分の環境で動かします。

## 公開中のBotの使用

1. 次のURLを開き、追加するサーバーを選択して認証します。サーバーの「サーバー管理」の権限が必要です。

   **[Mochi Vortexをサーバーに追加](https://discord.com/oauth2/authorize?client_id=1580007189253333175&scope=bot+applications.commands&permissions=8)**

2. サーバー設定の「ロール」で、Botのロールを処罰の対象にするロールより上に移動します。Botは、自身の最上位ロール以上のロールを持つユーザーを処罰できません。
3. [初期設定](index.md#初期設定)の手順2以降に従って、ログの出力先、処罰、AutoModを設定します。[Webの設定画面](https://vortex.mochi-hosting.com/)からも設定できます。

保存するデータと期間は、[データの取り扱い](privacy.md)を参照してください。

### Botの権限

追加時に「管理者」の権限を求めます。非公開のチャンネルも、AutoModとログの対象になります。対象から外す方法は、次のとおりです。

- AutoMod: `/ignore add`でチャンネルを登録します。
- メッセージの編集・削除のログ: チャンネルの権限設定にBotを追加し、「メッセージ履歴を読む」を拒否します。

「管理者」を付与しない場合は、追加時の画面で「管理者」のチェックを外し、Botのロールに次の権限を付与してください。

| 用途 | 権限 |
|---|---|
| 処罰 | メンバーをキック、メンバーをBAN、メンバーをタイムアウト、ロールの管理、ニックネームの管理 |
| メッセージの削除とログ | チャンネルを見る、メッセージを送信、埋め込みリンク、ファイルを添付、メッセージ履歴を読む、メッセージの管理、スレッドの管理、監査ログを表示 |
| 低速モード、ロックダウン、ミュートロール | チャンネルの管理、スレッドでメッセージを送信、公開スレッドの作成、プライベートスレッドの作成、リアクションの追加、接続、発言 |
| ボイスチャンネルの操作 | メンバーを移動 |
| 招待の管理、レイドモード | サーバー管理 |
| [フォーラム管理](forums.md) | チャンネルを見る、スレッドでメッセージを送信、スレッドの管理、埋め込みリンク、メッセージ履歴を読む |
| [レベル](levels.md) | チャンネルを見る、メッセージを送信、埋め込みリンク、ファイルを添付、メッセージ履歴を読む、ロールの管理 |
| `/setup externalapps` | 外部のアプリを使用 |

「管理者」を付与しない場合、次の制限があります。

- 非公開のチャンネルは、AutoModとログの対象になりません。対象にする場合や、ログの出力先にする場合は、そのチャンネルでBotに「チャンネルを見る」などの権限を許可してください。
- Botから見えないチャンネルがあると、`/setup muterole`は失敗します。
- `/announce`でメンション不可のロールに通知するには、Botに「@everyone、@here、全てのロールにメンション」の権限を追加してください。
- `/backup`の復元では、Botが持たない権限はロールに付与されません。

## セルフホスト

### 必要なもの

- Docker（Docker Compose）。使用しない場合は、Java 21とMaven。設定画面をビルドする場合は、さらにNode.js 24
- DiscordのBot

### Botの作成

1. [Discord Developer Portal](https://discord.com/developers/applications)で「New Application」をクリックし、アプリケーションを作成します。
2. 「Bot」ページで「Reset Token」をクリックし、トークンを控えます。トークンは第三者に公開しないでください。
3. 同じページの「Privileged Gateway Intents」で、「Server Members Intent」と「Message Content Intent」を有効にします。無効の場合、Botは起動に失敗します。
4. 「General Information」ページのApplication IDを控えます。

### サーバーへの追加

次のURLの`CLIENT_ID`をApplication IDに置き換えて、ブラウザで開きます。[Webの設定画面](web.md)を有効にしている場合は、ログインページの「サーバーに追加」からも追加できます。

```
https://discord.com/oauth2/authorize?client_id=CLIENT_ID&scope=bot+applications.commands&permissions=8
```

追加後は、「[公開中のBotの使用](#公開中のbotの使用)」の手順2以降と同じです。

### Dockerでの起動

リポジトリを取得し、`.env`を作成します。

```sh
DISCORD_BOT_TOKEN=Botのトークン
```

```sh
docker compose up -d
docker compose logs -f
```

ログに`Registered 49 slash commands`のような行が出力されれば、起動は完了です。データベース、ログ、アバターの画像、[チャンネルのエクスポート](channel-export.md)は、Dockerのボリューム（`vortex-data`、`vortex-logs`、`vortex-avatars`、`vortex-exports`）に保存されます。

### サーバーへのデプロイ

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

Bot、Webの設定画面、認証ページ、このドキュメント（`/docs/`）は、1つのコンテナで動作します。[リンクの転送先の検査](automod.md#リンクの転送先の検査)に使用するプロキシは、別のコンテナ（`link-proxy`）で動作します。

HTTPSを終端するリバースプロキシが別のマシンにある場合は、`.env`の`VORTEX_BIND`にこのマシンの内部ネットワーク（VPNなど）のアドレスを、`VORTEX_PORT`に公開するポートを指定します。インターネットから直接アクセスできるアドレスは指定しないでください。リバースプロキシの設定は、[Webの設定画面](web.md)を参照してください。

バージョンを固定するには、`.env`の`VORTEX_VERSION`にブランチ名またはタグ名を指定します。

### Dockerを使用しない起動

```sh
mvn package
java -jar target/Vortex-2.4-jar-with-dependencies.jar
```

リポジトリの`lists/`と`images/`があるディレクトリで起動してください。設定は、環境変数または起動するディレクトリの`application.conf`で指定します。

```hocon
bot-token = "Botのトークン"
```

### 設定項目

| `application.conf`のキー | 環境変数 | 既定 | 内容 |
|---|---|---|---|
| `bot-token` | `DISCORD_BOT_TOKEN` | なし | Botのトークン。必須 |
| `default-language` | `VORTEX_DEFAULT_LANGUAGE` | `ja` | Botの既定の言語（`ja`または`en`）。サーバーごとに`/language`で変更できる |
| `database.host` | なし | `./data/vortex-db` | H2のデータベースのファイル（拡張子なし） |
| `link-proxy` | `VORTEX_LINK_PROXY` | なし（`compose.yaml`では`link-proxy:3128`） | [リンクの転送先の検査](automod.md#リンクの転送先の検査)に使用するHTTPプロキシ（`ホスト名:ポート`）。未設定の場合、この検査は使用できない |
| `web.enabled` | `VORTEX_WEB_ENABLED` | `false` | [Webの設定画面](web.md)の有効・無効 |
| `web.port` | `VORTEX_WEB_PORT` | `8080` | 設定画面のポート |
| `web.public-url` | `VORTEX_WEB_PUBLIC_URL` | `http://localhost:8080` | ユーザーがブラウザで開くURL |
| `web.discord-client-id` | `DISCORD_APPLICATION_ID` | なし | Application ID |
| `web.discord-client-secret` | `DISCORD_CLIENT_SECRET` | なし | Developer Portalの「OAuth2」ページのClient Secret |
| `web.trusted-proxies` | `VORTEX_WEB_TRUSTED_PROXIES` | `0`（`compose.yaml`では`1`） | 前段のリバースプロキシの段数。[認証ページ](web.md)でIPアドレスの取得に使用 |
| `channel-export.enabled` | `VORTEX_CHANNEL_EXPORT_ENABLED` | `false` | [チャンネルのエクスポート](channel-export.md)の有効・無効。Webの設定画面も有効にする必要がある |
| `channel-export.max-archive-megabytes` | `VORTEX_CHANNEL_EXPORT_MAX_ARCHIVE_MEGABYTES` | `1024` | 1回のエクスポートの容量の上限（MB） |
| `channel-export.max-stored-megabytes` | `VORTEX_CHANNEL_EXPORT_MAX_STORED_MEGABYTES` | `10240` | 全サーバーの保存済みのエクスポートの合計の上限（MB）。超えている間は、新しいエクスポートを受け付けない |
| `channel-export.retention-days` | `VORTEX_CHANNEL_EXPORT_RETENTION_DAYS` | `7` | エクスポートの保存期間（日） |

すべての設定項目は、[`reference.conf`](https://github.com/aida0710/mochi-vortex/blob/master/src/main/resources/reference.conf)を参照してください。

### リンクの転送先の検査に使用するプロキシ

[リンクの転送先の検査](automod.md#リンクの転送先の検査)では、メンバーが投稿したURLに接続します。内部ネットワークへの接続に悪用されないよう、Botは直接接続せず、専用のプロキシのコンテナ（`link-proxy`）を経由します。

- `compose.yaml`と`deploy/compose.yaml`には、`link-proxy`が含まれています。追加の設定は必要ありません。
- `link-proxy`は、プライベートアドレスなどの内部のアドレスと、80番・443番以外のポートへの接続を拒否します。
- 接続先のサイトには、`link-proxy`を動かすマシンのIPアドレスが記録されます。自宅などのIPアドレスを知られたくない場合は、VPNなどを経由して外部に接続するネットワークを用意し、`compose.override.yaml`で`link-egress`に指定してください。

```yaml
networks:
  link-egress:
    name: 用意したネットワークの名前
    external: true
```

Dockerを使用しない場合は、[`link-proxy/squid.conf`](https://github.com/aida0710/mochi-vortex/blob/master/link-proxy/squid.conf)を参考にプロキシを用意し、`link-proxy`にアドレスを指定してください。

### AutoModのリスト

`lists/`には、AutoModが使用するリストがあります。編集後、サーバーの管理者が`/reload`を実行すると反映されます。

- `referral_domains.txt`: リファラルリンク・詐欺サイトとして扱うドメイン（サブドメインを含む）
- `copypastas.txt`: コピペとして検出する文章

`referral_domains.txt`と`copypastas.txt`は本家から引き継いだもので、2021年頃の内容です。詐欺リンクの対策には、Discord標準のAutoModの併用を推奨します。

### 更新

```sh
git pull
docker compose up -d --build
```

データベースに不足している列は、起動時に自動で追加されます。

### バックアップ

設定とストライクは、H2のデータベースファイル（`data/vortex-db.mv.db`）に保存されています。Botを停止してからコピーしてください。

```sh
docker compose stop
docker run --rm -v vortex_vortex-data:/data -v "$PWD":/backup busybox cp /data/vortex-db.mv.db /backup/
docker compose start
```

ボリューム名の接頭辞（`vortex_`）は、Composeのプロジェクト名（既定ではディレクトリ名）によって異なります。`docker volume ls`で確認してください。

サーバーごとの設定は、`/export`でJSONファイルとしてエクスポートできます。

`/backup`で作成したサーバー構成のバックアップは、同じボリュームの`data/backups/`に保存されます。認証記録のハッシュに使用する鍵は`data/verification.key`です。鍵を失うと、既存の認証記録と照合できなくなります。

チャンネルのエクスポートは、別のボリューム（`vortex-exports`）に保存されます。保存期間を過ぎると削除されるため、バックアップの対象にする必要はありません。
