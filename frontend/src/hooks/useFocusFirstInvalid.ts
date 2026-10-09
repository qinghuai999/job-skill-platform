import { useCallback, useEffect, useRef, useState, type RefObject } from 'react';

interface FocusFirstInvalid {
  formRef: RefObject<HTMLFormElement | null>;
  /** Call after setting validation errors; focus moves once they have rendered. */
  focusFirstInvalid: () => void;
}

/**
 * After a failed submit, moves focus to the first invalid control so keyboard and
 * screen-reader users land on the problem (the control's error text is read with it).
 */
export function useFocusFirstInvalid(): FocusFirstInvalid {
  const formRef = useRef<HTMLFormElement>(null);
  const [request, setRequest] = useState(0);

  useEffect(() => {
    if (request > 0) {
      formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
    }
  }, [request]);

  const focusFirstInvalid = useCallback(() => {
    setRequest((current) => current + 1);
  }, []);

  return { formRef, focusFirstInvalid };
}
