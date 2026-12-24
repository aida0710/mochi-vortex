import { useRef, type RefObject } from 'react';

/** サーバー側の上限（MessageTemplate.MAX_LENGTH） */
export const MAX_TEMPLATE_LENGTH = 1500;

type TemplateInput = {
  /** 文面の入力欄に渡す */
  inputRef: RefObject<HTMLTextAreaElement | null>;
  /** カーソルの位置に文字列を挿入する。上限の文字数を超えるなら何もしない */
  insert: (text: string) => void;
};

/** 変数やメンションを、カーソルの位置に挿入できる文面の入力欄 */
export function useTemplateInput(template: string, onChange: (template: string) => void): TemplateInput {
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const insert = (text: string) => {
    const input = inputRef.current!;
    const { selectionStart, selectionEnd } = input;
    const inserted = template.slice(0, selectionStart) + text + template.slice(selectionEnd);
    if (inserted.length > MAX_TEMPLATE_LENGTH) return;
    onChange(inserted);
    // 書き換えた文面が入力欄に反映されてから、挿入した文字の後ろにカーソルを置く
    requestAnimationFrame(() => {
      input.focus();
      input.setSelectionRange(selectionStart + text.length, selectionStart + text.length);
    });
  };
  return { inputRef, insert };
}
