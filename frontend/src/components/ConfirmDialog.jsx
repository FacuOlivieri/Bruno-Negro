import { useEffect, useRef } from 'react';

// <dialog> modal, como el menú de categorías: Escape y foco atrapado vienen del navegador.
// Se monta solo mientras hay algo para confirmar.
export default function ConfirmDialog({ title, children, confirmLabel, busyLabel = 'Eliminando…', busy, error, onConfirm, onCancel }) {
  const dialog = useRef(null);
  useEffect(() => { dialog.current.showModal(); }, []);
  return (
    <dialog ref={dialog} className="confirm" closedby="any" aria-labelledby="confirm-title" onClose={onCancel}>
      <h2 id="confirm-title">{title}</h2>
      {children}
      <p className="error" role="alert">{error}</p>
      <div className="confirm-actions">
        <button type="button" className="button secondary" onClick={() => dialog.current.close()} disabled={busy}>Cancelar</button>
        <button type="button" className="button danger" onClick={onConfirm} disabled={busy}>
          {busy ? busyLabel : confirmLabel}
        </button>
      </div>
    </dialog>
  );
}
