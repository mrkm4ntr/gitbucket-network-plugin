import React from 'react';
import assert from 'assert';
import { shallow } from 'enzyme';
import OverlayTrigger from 'react-bootstrap/lib/OverlayTrigger';
import Commit from '../../scripts/components/Commit';
import Message from '../../scripts/components/Message';

const baseProps = {
  maxLane: 1,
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
};

describe('Commit', () => {
  it('renders the commit dot and avatar image', () => {
    const wrapper = shallow(<Commit {...baseProps} />);
    assert.strictEqual(wrapper.find('circle').length, 1);
    assert.strictEqual(wrapper.find('image').prop('xlinkHref'), baseProps.avatarUrl);
  });

  it('passes the message and joined refs through to Message', () => {
    const wrapper = shallow(<Commit {...baseProps} message="fix bug" refs={['main', 'v1.0']} />);
    const message = wrapper.find(Message);
    assert.strictEqual(message.prop('refs'), 'main v1.0');
    assert.strictEqual(message.children().text(), 'fix bug');
  });

  it('cycles the lane color pallet', () => {
    const wrapper = shallow(<Commit {...baseProps} lane={5} />);
    // pallet has 5 entries, so lane 5 wraps back to the first color (#000000)
    assert.strictEqual(wrapper.find('circle').prop('fill'), '#000000');
  });

  it('draws one path per parent', () => {
    const parents = [{ index: 1, lane: 0 }, { index: 2, lane: 0 }];
    const wrapper = shallow(<Commit {...baseProps} parents={parents} />);
    assert.strictEqual(wrapper.find('path').length, 2);
  });

  it('wraps the dot and avatar in a tooltip with the commit id, author and full message', () => {
    const wrapper = shallow(<Commit
      {...baseProps}
      id="abc1234567"
      fullMessage={'fix bug\n\nlonger explanation'}
      authorName="Jane Doe"
    />);
    const triggers = wrapper.find(OverlayTrigger);
    assert.strictEqual(triggers.length, 2);

    const tooltipText = shallow(triggers.first().prop('overlay')).text();
    assert(tooltipText.includes('abc1234'));
    assert(tooltipText.includes('Jane Doe'));
    assert(tooltipText.includes('longer explanation'));
  });

  it('formats the tooltip date from the commit timestamp', () => {
    const wrapper = shallow(<Commit {...baseProps} date={1700000000000} />);
    const tooltipText = shallow(wrapper.find(OverlayTrigger).first().prop('overlay')).text();
    assert(tooltipText.includes(new Date(1700000000000).toLocaleString()));
  });
});
