/** ボタンに使う線のアイコン。名前はボタンの aria-label で付けるので、読み上げからは外す */
function LineIcon({ path }: { path: string }) {
  return (
    <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <path d={path} />
    </svg>
  );
}

export function MenuIcon() {
  return <LineIcon path="M4 6h16M4 12h16M4 18h16" />;
}

export function CloseIcon() {
  return <LineIcon path="M6 6l12 12M18 6L6 18" />;
}
