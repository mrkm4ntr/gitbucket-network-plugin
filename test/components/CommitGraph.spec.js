import React from 'react';
import assert from 'assert';
import { shallow } from 'enzyme';
import CommitGraph from '../../scripts/components/CommitGraph';
import Commit from '../../scripts/components/Commit';

const commit = (overrides = {}) => Object.assign({
  index: 0,
  lane: 0,
  message: 'a commit',
  fullMessage: 'a commit',
  authorName: 'Tester',
  date: 1700000000000,
  parents: [],
  id: 'abc123',
  avatarUrl: 'https://example.com/avatar.png',
  refs: [],
}, overrides);

describe('CommitGraph', () => {
  it('renders no Commit rows and a zero-height svg when there are no commits', () => {
    const wrapper = shallow(<CommitGraph maxLane={0} commits={[]} />);
    assert.strictEqual(wrapper.find(Commit).length, 0);
    assert.strictEqual(wrapper.find('svg').prop('height'), 0);
  });

  it('renders one Commit row per commit, 30px tall each', () => {
    const commits = [commit({ index: 0, id: 'a' }), commit({ index: 1, id: 'b' })];
    const wrapper = shallow(<CommitGraph maxLane={1} commits={commits} />);
    assert.strictEqual(wrapper.find(Commit).length, 2);
    assert.strictEqual(wrapper.find('svg').prop('height'), 60);
  });

  it('passes maxLane through to each Commit', () => {
    const wrapper = shallow(<CommitGraph maxLane={3} commits={[commit()]} />);
    assert.strictEqual(wrapper.find(Commit).prop('maxLane'), 3);
  });
});
