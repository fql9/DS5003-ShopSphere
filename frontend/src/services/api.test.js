import { describe, expect, it } from 'vitest';
import { getApiError } from './api.js';

describe('getApiError', () => {
  it('reads RFC 7807 detail and stable code from the backend', () => {
    const err = {
      response: {
        status: 409,
        data: { title: 'Conflict', detail: 'Cart is empty', code: 'CART_EMPTY' }
      }
    };
    expect(getApiError(err)).toMatchObject({
      message: 'Cart is empty',
      code: 'CART_EMPTY',
      status: 409
    });
  });

  it('appends field errors to the message', () => {
    const err = {
      response: {
        status: 400,
        data: {
          detail: 'Request validation failed',
          code: 'VALIDATION_FAILED',
          fieldErrors: { email: ['must be a well-formed email address'] }
        }
      }
    };
    const result = getApiError(err);
    expect(result.message).toContain('Request validation failed');
    expect(result.message).toContain('email: must be a well-formed email address');
    expect(result.fieldErrors).toEqual({ email: ['must be a well-formed email address'] });
  });

  it('reports a network error when there is no response', () => {
    const result = getApiError(new Error('Network Error'));
    expect(result.code).toBe('NETWORK_ERROR');
    expect(result.status).toBeNull();
  });

  it('uses plain string bodies and falls back to the supplied message', () => {
    expect(getApiError({ response: { status: 500, data: 'boom' } }).message).toBe('boom');
    const fallback = getApiError({ response: { status: 500, data: {} } }, 'custom fallback');
    expect(fallback.message).toBe('custom fallback');
    expect(fallback.status).toBe(500);
  });
});
