import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { DuckTable } from './DuckTable';

const ducks = [
  { id: 1, color: 'Red' as const, size: 'XLarge' as const, price: 200, quantity: 10000, version: 0 },
  { id: 2, color: 'Black' as const, size: 'Small' as const, price: 3.2, quantity: 5, version: 0 },
];

describe('DuckTable', () => {
  it('renders one row per duck with price in USD', () => {
    render(<DuckTable ducks={ducks} order="asc" onToggleOrder={() => {}} onEdit={() => {}} onDelete={() => {}} />);

    const rows = screen.getAllByRole('row');
    expect(rows).toHaveLength(3);
    expect(within(rows[1]).getByText('200.00 USD')).toBeInTheDocument();
    expect(within(rows[2]).getByText('3.20 USD')).toBeInTheDocument();
  });

  it('toggles the quantity sort and reports edit and delete clicks', async () => {
    const onToggleOrder = vi.fn();
    const onEdit = vi.fn();
    const onDelete = vi.fn();
    render(<DuckTable ducks={ducks} order="asc" onToggleOrder={onToggleOrder} onEdit={onEdit} onDelete={onDelete} />);

    await userEvent.click(screen.getByRole('button', { name: /Quantity/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Edit duck 2' }));
    await userEvent.click(screen.getByRole('button', { name: 'Delete duck 1' }));

    expect(onToggleOrder).toHaveBeenCalled();
    expect(onEdit).toHaveBeenCalledWith(ducks[1]);
    expect(onDelete).toHaveBeenCalledWith(ducks[0]);
  });

  it('shows an empty state', () => {
    render(<DuckTable ducks={[]} order="asc" onToggleOrder={() => {}} onEdit={() => {}} onDelete={() => {}} />);
    expect(screen.getByText(/No ducks/)).toBeInTheDocument();
  });
});
