import type { Duck, DuckChanges, NewDuck, SortOrder } from './types';

/** An error response from the API (RFC 9457 problem details). */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    message: string,
  ) {
    super(message);
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...init?.headers },
  });
  if (!response.ok) {
    throw new ApiError(response.status, await problemMessage(response));
  }
  return (response.status === 204 ? undefined : await response.json()) as T;
}

async function problemMessage(response: Response): Promise<string> {
  try {
    const problem = await response.json();
    const fieldErrors: { field: string; message: string }[] = problem.errors ?? [];
    if (fieldErrors.length > 0) {
      return fieldErrors.map((e) => `${e.field} ${e.message}`).join('; ');
    }
    return problem.detail ?? problem.title ?? `Request failed (${response.status})`;
  } catch {
    return `Request failed (${response.status})`;
  }
}

export const duckApi = {
  list: (order: SortOrder) => request<Duck[]>(`/api/ducks?order=${order}`),

  add: (duck: NewDuck) =>
    request<{ duck: Duck; merged: boolean }>('/api/ducks', { method: 'POST', body: JSON.stringify(duck) }),

  update: (id: number, changes: DuckChanges) =>
    request<Duck>(`/api/ducks/${id}`, { method: 'PATCH', body: JSON.stringify(changes) }),

  remove: (id: number) => request<void>(`/api/ducks/${id}`, { method: 'DELETE' }),
};
