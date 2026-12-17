import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';

const duck = { id: 1, color: 'Red', size: 'Large', price: 10, quantity: 5, version: 0 };

function mockFetch() {
  const calls: { url: string; method: string }[] = [];
  vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET';
    calls.push({ url, method });
    if (method === 'DELETE') return new Response(null, { status: 204 });
    return new Response(JSON.stringify(calls.some((c) => c.method === 'DELETE') ? [] : [duck]), { status: 200 });
  }));
  return calls;
}

describe('App', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('deletes only after confirmation', async () => {
    const calls = mockFetch();
    render(<App />);

    await userEvent.click(await screen.findByRole('button', { name: 'Delete duck 1' }));
    expect(screen.getByRole('dialog')).toHaveTextContent('Delete duck #1');
    expect(calls.some((c) => c.method === 'DELETE')).toBe(false);

    await userEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(calls.some((c) => c.method === 'DELETE')).toBe(false);

    await userEvent.click(screen.getByRole('button', { name: 'Delete duck 1' }));
    await userEvent.click(screen.getByRole('button', { name: 'Delete' }));

    expect(calls).toContainEqual({ url: '/api/ducks/1', method: 'DELETE' });
    expect(await screen.findByText(/No ducks/)).toBeInTheDocument();
  });
});
