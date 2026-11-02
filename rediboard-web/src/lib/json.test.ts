import { describe, expect, it } from 'vitest'
import { INVALID_JSON_ERROR, formatJsonString, minifyJsonString } from './json'

describe('json utilities', () => {
  it('givenValidAndInvalidJson_whenFormatAndMinifyCalled_thenReturnsExpectedResult', () => {
    expect(formatJsonString('{"a":1,"b":2}')).toEqual({
      ok: true,
      value: '{\n  "a": 1,\n  "b": 2\n}',
    })
    expect(minifyJsonString('{\n  "a": 1,\n  "b": 2\n}')).toEqual({
      ok: true,
      value: '{"a":1,"b":2}',
    })
    expect(formatJsonString('not-json')).toEqual({
      ok: false,
      error: INVALID_JSON_ERROR,
    })
    expect(minifyJsonString('not-json')).toEqual({
      ok: false,
      error: INVALID_JSON_ERROR,
    })
  })
})
