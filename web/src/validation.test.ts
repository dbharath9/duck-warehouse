import { validateDuckForm } from './validation';

const valid = { color: 'Red', size: 'Large', price: '10.50', quantity: '5' };

describe('validateDuckForm', () => {
  it('accepts a valid duck', () => {
    expect(validateDuckForm(valid, 'add')).toEqual({});
  });

  it.each(['0', '-1', '1.999', 'abc', '', '123456789'])('rejects price %s', (price) => {
    expect(validateDuckForm({ ...valid, price }, 'add').price).toBeDefined();
  });

  it('requires at least one unit when adding but allows zero when editing', () => {
    expect(validateDuckForm({ ...valid, quantity: '0' }, 'add').quantity).toBeDefined();
    expect(validateDuckForm({ ...valid, quantity: '0' }, 'edit').quantity).toBeUndefined();
  });

  it.each(['1.5', '-3', '1000001', 'x'])('rejects quantity %s', (quantity) => {
    expect(validateDuckForm({ ...valid, quantity }, 'edit').quantity).toBeDefined();
  });

  it('requires color and size', () => {
    const errors = validateDuckForm({ ...valid, color: '', size: '' }, 'add');
    expect(errors.color).toBeDefined();
    expect(errors.size).toBeDefined();
  });
});
