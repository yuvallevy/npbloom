import { describe, expect, it } from 'vitest';
import { render } from '@testing-library/react';
import SentenceView from '../../components/SentenceView';
import { CoordsInPlot, EntitySet, PositionedAnchoredTree } from 'npbloom-core';

describe('sentence rendering', () => {
  const tree = new PositionedAnchoredTree(
    'IOVaVs',
    'Noun verb phrases.',
    EntitySet.of([]),
    new CoordsInPlot(-100, 20),
    123,
  );

  it('renders an input box with the sentence', () => {
    expect(render(
      <SentenceView tree={tree} treeId="t123456" />
    ).asFragment()).toMatchSnapshot();
  });
});
