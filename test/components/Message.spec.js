import React from 'react';
import assert from 'assert';
import { shallow } from 'enzyme';
import Message from '../../scripts/components/Message';

describe('Message', () => {
  it('renders just the message text when there are no refs', () => {
    const wrapper = shallow(<Message x={10} color="#000000">a commit</Message>);
    assert.strictEqual(wrapper.find('rect').length, 0);
    assert.strictEqual(wrapper.find('text').last().text(), 'a commit');
  });

  it('renders a ref badge before the message when refs are present', () => {
    const wrapper = shallow(<Message x={10} color="#000000" refs="main">a commit</Message>);
    assert.strictEqual(wrapper.find('rect').length, 1);
    assert.strictEqual(wrapper.find('text').first().text(), 'main');
    assert.strictEqual(wrapper.find('text').last().text(), 'a commit');
  });
});
