import { describe, expect, it } from 'vitest';

import { getPaginationItems } from './paginationItems';

describe('getPaginationItems', () => {
  it('lists every page when there are only a few', () => {
    expect(getPaginationItems(0, 1)).toEqual([0]);
    expect(getPaginationItems(1, 2)).toEqual([0, 1]);
    expect(getPaginationItems(2, 5)).toEqual([0, 1, 2, 3, 4]);
  });

  it('keeps the first, last and neighbouring pages and marks the gaps', () => {
    expect(getPaginationItems(5, 10)).toEqual([0, 'gap', 4, 5, 6, 'gap', 9]);
    expect(getPaginationItems(0, 10)).toEqual([0, 1, 'gap', 9]);
    expect(getPaginationItems(9, 10)).toEqual([0, 'gap', 8, 9]);
  });

  it('shows a page instead of a gap that would hide only that page', () => {
    expect(getPaginationItems(3, 10)).toEqual([0, 1, 2, 3, 4, 'gap', 9]);
    expect(getPaginationItems(6, 10)).toEqual([0, 'gap', 5, 6, 7, 8, 9]);
  });

  it('returns nothing when there are no pages', () => {
    expect(getPaginationItems(0, 0)).toEqual([]);
  });
});
