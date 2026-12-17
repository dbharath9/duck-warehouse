import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { DuckForm } from './DuckForm';

const duck = { id: 7, color: 'Green' as const, size: 'Medium' as const, price: 8.75, quantity: 100, version: 2 };

describe('DuckForm', () => {
  it('adds a duck with every field', async () => {
    const onSubmit = vi.fn();
    render(<DuckForm mode="add" onSubmit={onSubmit} onCancel={() => {}} />);

    await userEvent.selectOptions(screen.getByLabelText('Color'), 'Red');
    await userEvent.selectOptions(screen.getByLabelText('Size'), 'XLarge');
    await userEvent.type(screen.getByLabelText('Price (USD)'), '200');
    await userEvent.type(screen.getByLabelText('Quantity'), '10000');
    await userEvent.click(screen.getByRole('button', { name: 'Add duck' }));

    expect(onSubmit).toHaveBeenCalledWith({ color: 'Red', size: 'XLarge', price: 200, quantity: 10000 });
  });

  it('shows errors and does not submit invalid input', async () => {
    const onSubmit = vi.fn();
    render(<DuckForm mode="add" onSubmit={onSubmit} onCancel={() => {}} />);

    await userEvent.type(screen.getByLabelText('Price (USD)'), '0');
    await userEvent.click(screen.getByRole('button', { name: 'Add duck' }));

    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText('Choose a color')).toBeInTheDocument();
    expect(screen.getByText(/price above 0/)).toBeInTheDocument();
  });

  it('in edit mode shows color and size read-only and edits price and quantity', async () => {
    const onSubmit = vi.fn();
    render(<DuckForm mode="edit" duck={duck} onSubmit={onSubmit} onCancel={() => {}} />);

    expect(screen.getByLabelText('Color')).toBeDisabled();
    expect(screen.getByLabelText('Size')).toBeDisabled();
    expect(screen.getByLabelText('Color')).toHaveValue('Green');
    expect(screen.getByLabelText('Price (USD)')).toHaveValue('8.75');

    const quantity = screen.getByLabelText('Quantity');
    await userEvent.clear(quantity);
    await userEvent.type(quantity, '0');
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }));

    expect(onSubmit).toHaveBeenCalledWith({ color: 'Green', size: 'Medium', price: 8.75, quantity: 0 });
  });

  it('shows the server error', () => {
    render(<DuckForm mode="edit" duck={duck} serverError="Duck 7 was changed" onSubmit={() => {}} onCancel={() => {}} />);
    expect(screen.getByRole('alert')).toHaveTextContent('Duck 7 was changed');
  });
});
