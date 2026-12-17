import type { Duck, SortOrder } from '../types';
import { formatUsd } from '../format';

interface DuckTableProps {
  ducks: Duck[];
  order: SortOrder;
  onToggleOrder: () => void;
  onEdit: (duck: Duck) => void;
  onDelete: (duck: Duck) => void;
}

export function DuckTable({ ducks, order, onToggleOrder, onEdit, onDelete }: DuckTableProps) {
  if (ducks.length === 0) {
    return <p className="empty">No ducks in the warehouse yet.</p>;
  }
  return (
    <table>
      <thead>
        <tr>
          <th>ID</th>
          <th>Color</th>
          <th>Size</th>
          <th className="num">Price</th>
          <th className="num" aria-sort={order === 'asc' ? 'ascending' : 'descending'}>
            <button type="button" className="link" onClick={onToggleOrder}>
              Quantity {order === 'asc' ? '▲' : '▼'}
            </button>
          </th>
          <th>Actions</th>
        </tr>
      </thead>
      <tbody>
        {ducks.map((duck) => (
          <tr key={duck.id}>
            <td>{duck.id}</td>
            <td>{duck.color}</td>
            <td>{duck.size}</td>
            <td className="num">{formatUsd(duck.price)}</td>
            <td className="num">{duck.quantity}</td>
            <td>
              <button type="button" className="link" onClick={() => onEdit(duck)} aria-label={`Edit duck ${duck.id}`}>
                edit
              </button>
              {' / '}
              <button
                type="button"
                className="link danger"
                onClick={() => onDelete(duck)}
                aria-label={`Delete duck ${duck.id}`}
              >
                delete
              </button>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
