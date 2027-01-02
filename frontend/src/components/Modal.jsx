import { useEffect, useId, useRef } from 'react';

/**
 * Dialog built on the native <dialog> element, which keeps focus inside, closes on Escape and
 * returns focus to the button that opened it. Render it to open it; onClose runs when it closes.
 * A button inside a <form method="dialog"> closes it. While dismissible is false, Escape is ignored.
 */
export default function Modal({ title, onClose, dismissible = true, children }) {
  const dialogRef = useRef(null);
  const titleId = useId();

  useEffect(() => {
    dialogRef.current.showModal();
  }, []);

  function handleCancel(event) {
    if (!dismissible) {
      event.preventDefault();
    }
  }

  return (
    <dialog ref={dialogRef} className="modal" aria-labelledby={titleId} onCancel={handleCancel} onClose={onClose}>
      <h2 id={titleId}>{title}</h2>
      {children}
    </dialog>
  );
}
