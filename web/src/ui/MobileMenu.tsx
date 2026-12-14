import { useEffect, useRef, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';
import { useI18n } from '../i18n/I18nContext';
import { CloseIcon, MenuIcon } from './icons';

/** 狭い画面で使うハンバーガーメニュー。ボタンを押すと、画面の右から中身が出る */
export function MobileMenu({ children }: { children: ReactNode }) {
  const { t } = useI18n();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const location = useLocation();

  // メニューのリンクでページを移ったら閉じる。key は、今と同じページのリンクを押したときも変わる
  useEffect(() => dialogRef.current?.close(), [location.key]);

  return (
    <>
      <button
        type="button"
        className="icon-button menu-button"
        aria-label={t.common.openMenu}
        aria-haspopup="dialog"
        onClick={() => dialogRef.current?.showModal()}
      >
        <MenuIcon />
      </button>
      <dialog
        ref={dialogRef}
        className="mobile-menu"
        aria-label={t.common.menu}
        // 中身は dialog 全体を覆うので、dialog 自体が押されるのはメニューの外（背景）を押したとき
        onClick={(event) => {
          if (event.target === event.currentTarget) event.currentTarget.close();
        }}
      >
        <div className="mobile-menu-content">
          <button type="button" className="icon-button" aria-label={t.common.closeMenu} onClick={() => dialogRef.current?.close()}>
            <CloseIcon />
          </button>
          {children}
        </div>
      </dialog>
    </>
  );
}
