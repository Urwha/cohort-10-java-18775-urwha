import { useState } from 'react';
import { errorMessage } from '../api/errors';
import Modal from './Modal';

/** Asks before a destructive action. onConfirm may be async; a failure is shown in the dialog. */
export default function ConfirmDialog({ title, message, confirmLabel, onConfirm, onClose }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);

  async function handleConfirm() {
    setBusy(true);
    setError(null);
    try {
      await onConfirm();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  }

  return (
    <Modal title={title} onClose={onClose} dismissible={!busy}>
      <p>{message}</p>
      {error && <p className="form-error" role="alert">{error}</p>}
      {/* method="dialog": Cancel closes the dialog natively, which also restores focus */}
      <form method="dialog" className="modal-actions">
        <button type="submit" className="button-secondary" disabled={busy}>Cancel</button>
        <button type="button" className="button-danger" onClick={handleConfirm} disabled={busy}>
          {busy ? 'Working…' : confirmLabel}
        </button>
      </form>
    </Modal>
  );
}
