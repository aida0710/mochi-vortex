import { defineConfig } from 'vitepress';

const REPOSITORY_URL = 'https://github.com/aida0710/mochi-vortex';

// VitePressの標準テーマをそのまま使う。見た目の調整は足さない
export default defineConfig({
  lang: 'ja',
  title: 'Mochi Vortex',
  description: 'Discordのモデレーション用Bot「Mochi Vortex」のドキュメント',
  head: [['link', { rel: 'icon', type: 'image/png', href: '/docs/icon.png' }]],
  // Botのコンテナが、設定画面と同じ場所の /docs/ で配る。単純なファイルの配信なので、拡張子つきのURLにする
  base: '/docs/',
  cleanUrls: false,
  themeConfig: {
    logo: '/icon.png',
    nav: [
      { text: '導入', link: '/setup' },
      { text: 'コマンド一覧', link: '/commands' },
    ],
    sidebar: [
      {
        text: 'ガイド',
        items: [
          { text: 'はじめに', link: '/' },
          { text: '導入', link: '/setup' },
          { text: 'コマンド一覧', link: '/commands' },
          { text: 'ストライクと処罰、AutoMod', link: '/automod' },
          { text: 'ログ', link: '/logs' },
          { text: 'フォーラム管理', link: '/forums' },
          { text: 'レベル', link: '/levels' },
          { text: 'チャンネルのエクスポート', link: '/channel-export' },
          { text: 'Webの設定画面', link: '/web' },
        ],
      },
      {
        text: 'リファレンス',
        items: [
          { text: 'データの取り扱い', link: '/privacy' },
          { text: '本家との違い', link: '/differences' },
          { text: '開発', link: '/development' },
        ],
      },
    ],
    socialLinks: [{ icon: 'github', link: REPOSITORY_URL }],
    outline: { label: 'このページの内容', level: [2, 3] },
    docFooter: { prev: '前のページ', next: '次のページ' },
    darkModeSwitchLabel: 'テーマ',
    lightModeSwitchTitle: 'ライトモードに切り替え',
    darkModeSwitchTitle: 'ダークモードに切り替え',
    sidebarMenuLabel: 'メニュー',
    returnToTopLabel: 'ページの先頭へ',
    search: {
      provider: 'local',
      options: {
        translations: {
          button: { buttonText: '検索', buttonAriaLabel: '検索' },
          modal: {
            noResultsText: '一致する結果がありません:',
            resetButtonTitle: '検索をクリア',
            footer: { selectText: '開く', navigateText: '移動', closeText: '閉じる' },
          },
        },
      },
    },
  },
});
