import { useCallback, useEffect, useState } from 'react';
import { ApiError, duckApi } from './api';
import { ConfirmDialog } from './components/ConfirmDialog';
import { DuckForm } from './components/DuckForm';
import { DuckTable } from './components/DuckTable';
import { Modal } from './components/Modal';
import type { Duck, NewDuck, SortOrder } from './types';

type Editing = { mode: 'add' } | { mode: 'edit'; duck: Duck };

export default function App() {
  const [ducks, setDucks] = useState<Duck[]>([]);
  const [order, setOrder] = useState<SortOrder>('asc');
  const [loadError, setLoadError] = useState<string>();
  const [notice, setNotice] = useState<string>();
  const [editing, setEditing] = useState<Editing>();
  const [formError, setFormError] = useState<string>();
  const [deleting, setDeleting] = useState<Duck>();
  const [busy, setBusy] = useState(false);

  const reload = useCallback(async () => {
    try {
      setDucks(await duckApi.list(order));
      setLoadError(undefined);
    } catch (e) {
      setLoadError(message(e));
    }
  }, [order]);

  useEffect(() => {
    void reload();
  }, [reload]);

  const closeForm = () => {
    setEditing(undefined);
    setFormError(undefined);
  };

  const save = async (values: NewDuck) => {
    if (!editing) return;
    setBusy(true);
    try {
      if (editing.mode === 'add') {
        const { duck, merged } = await duckApi.add(values);
        setNotice(merged ? `Added to existing duck #${duck.id} (now ${duck.quantity} units)` : `Created duck #${duck.id}`);
      } else {
        const { duck } = editing;
        await duckApi.update(duck.id, { price: values.price, quantity: values.quantity, version: duck.version });
        setNotice(`Saved duck #${duck.id}`);
      }
      closeForm();
      await reload();
    } catch (e) {
      setFormError(message(e));
      if (e instanceof ApiError && (e.status === 409 || e.status === 404)) await reload();
    } finally {
      setBusy(false);
    }
  };

  const confirmDelete = async () => {
    if (!deleting) return;
    setBusy(true);
    try {
      await duckApi.remove(deleting.id);
      setNotice(`Deleted duck #${deleting.id}`);
    } catch (e) {
      setNotice(message(e));
    } finally {
      setDeleting(undefined);
      setBusy(false);
      await reload();
    }
  };

  return (
    <main>
      <h1>Duck Warehouse</h1>
      <div className="toolbar">
        <button type="button" className="primary" onClick={() => setEditing({ mode: 'add' })}>
          Add duck
        </button>
        {notice && (
          <span className="notice" role="status">
            {notice}
          </span>
        )}
      </div>

      {loadError ? (
        <p className="error" role="alert">
          Could not load ducks: {loadError}
        </p>
      ) : (
        <DuckTable
          ducks={ducks}
          order={order}
          onToggleOrder={() => setOrder((o) => (o === 'asc' ? 'desc' : 'asc'))}
          onEdit={(duck) => setEditing({ mode: 'edit', duck })}
          onDelete={setDeleting}
        />
      )}

      {editing && (
        <Modal title={editing.mode === 'add' ? 'Add duck' : `Edit duck #${editing.duck.id}`} onClose={closeForm}>
          <DuckForm
            mode={editing.mode}
            duck={editing.mode === 'edit' ? editing.duck : undefined}
            serverError={formError}
            busy={busy}
            onSubmit={save}
            onCancel={closeForm}
          />
        </Modal>
      )}

      {deleting && (
        <ConfirmDialog
          title="Delete duck?"
          message={`Delete duck #${deleting.id} (${deleting.color} ${deleting.size}, ${deleting.quantity} units)?`}
          confirmLabel="Delete"
          busy={busy}
          onConfirm={confirmDelete}
          onCancel={() => setDeleting(undefined)}
        />
      )}
    </main>
  );
}

function message(e: unknown): string {
  return e instanceof Error ? e.message : 'Unexpected error';
}
