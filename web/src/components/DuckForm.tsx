import { useState, type FormEvent } from 'react';
import { COLORS, SIZES, type Duck, type NewDuck } from '../types';
import { validateDuckForm, type DuckFormErrors, type DuckFormValues } from '../validation';

interface DuckFormProps {
  /** add: every field; edit: only price and quantity, color and size are shown read-only. */
  mode: 'add' | 'edit';
  duck?: Duck;
  serverError?: string;
  busy?: boolean;
  onSubmit: (values: NewDuck) => void;
  onCancel: () => void;
}

/** One form for adding and editing ducks. */
export function DuckForm({ mode, duck, serverError, busy, onSubmit, onCancel }: DuckFormProps) {
  const [values, setValues] = useState<DuckFormValues>({
    color: duck?.color ?? '',
    size: duck?.size ?? '',
    price: duck ? duck.price.toFixed(2) : '',
    quantity: duck ? String(duck.quantity) : '',
  });
  const [errors, setErrors] = useState<DuckFormErrors>({});
  const readOnly = mode === 'edit';

  const set = (field: keyof DuckFormValues) => (e: { target: { value: string } }) =>
    setValues((v) => ({ ...v, [field]: e.target.value }));

  const submit = (e: FormEvent) => {
    e.preventDefault();
    const found = validateDuckForm(values, mode);
    setErrors(found);
    if (Object.keys(found).length > 0) return;
    onSubmit({
      color: values.color as NewDuck['color'],
      size: values.size as NewDuck['size'],
      price: Number(values.price),
      quantity: Number(values.quantity),
    });
  };

  return (
    <form onSubmit={submit} noValidate>
      <Field label="Color" error={errors.color}>
        <select id="color" value={values.color} onChange={set('color')} disabled={readOnly}>
          <option value="">Select…</option>
          {COLORS.map((c) => (
            <option key={c}>{c}</option>
          ))}
        </select>
      </Field>
      <Field label="Size" error={errors.size}>
        <select id="size" value={values.size} onChange={set('size')} disabled={readOnly}>
          <option value="">Select…</option>
          {SIZES.map((s) => (
            <option key={s}>{s}</option>
          ))}
        </select>
      </Field>
      <Field label="Price (USD)" error={errors.price}>
        <input id="price" inputMode="decimal" value={values.price} onChange={set('price')} />
      </Field>
      <Field label="Quantity" error={errors.quantity}>
        <input id="quantity" inputMode="numeric" value={values.quantity} onChange={set('quantity')} />
      </Field>

      {readOnly && <p className="hint">Color and size cannot be changed.</p>}
      {serverError && (
        <p className="error" role="alert">
          {serverError}
        </p>
      )}

      <div className="actions">
        <button type="button" onClick={onCancel}>
          Cancel
        </button>
        <button type="submit" className="primary" disabled={busy}>
          {mode === 'add' ? 'Add duck' : 'Save changes'}
        </button>
      </div>
    </form>
  );
}

function Field({ label, error, children }: { label: string; error?: string; children: React.ReactElement<{ id: string }> }) {
  const id = children.props.id;
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      {children}
      {error && <span className="field-error">{error}</span>}
    </div>
  );
}
