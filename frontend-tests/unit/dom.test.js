import { describe, expect, it, vi } from 'vitest';
import { el, formRow, messageBox } from '../../frontend/src/dom.js';

describe('el', () => {
  it('creates an element with default empty attributes', () => {
    const div = el('div');
    expect(div.tagName).toBe('DIV');
    expect(div.attributes.length).toBe(0);
    expect(div.childNodes.length).toBe(0);
  });

  it('handles null attributes object gracefully', () => {
    const span = el('span', null, 'hello');
    expect(span.tagName).toBe('SPAN');
    expect(span.textContent).toBe('hello');
  });

  it('sets className, text, and standard attributes', () => {
    const link = el('a', {
      className: 'nav-link active',
      href: '#/courses/1',
      'data-testid': 'course-link',
      tabindex: 0,
      text: 'مشاهده درس',
    });
    expect(link.className).toBe('nav-link active');
    expect(link.getAttribute('href')).toBe('#/courses/1');
    expect(link.getAttribute('data-testid')).toBe('course-link');
    expect(link.getAttribute('tabindex')).toBe('0');
    expect(link.textContent).toBe('مشاهده درس');
  });

  it('sets boolean true attributes as empty string and skips null/undefined/false', () => {
    const input = el('input', {
      type: 'text',
      required: true,
      disabled: false,
      placeholder: undefined,
      title: null,
    });
    expect(input.getAttribute('type')).toBe('text');
    expect(input.hasAttribute('required')).toBe(true);
    expect(input.getAttribute('required')).toBe('');
    expect(input.hasAttribute('disabled')).toBe(false);
    expect(input.hasAttribute('placeholder')).toBe(false);
    expect(input.hasAttribute('title')).toBe(false);
  });

  it('attaches event listeners for on* function attributes', () => {
    const onClick = vi.fn();
    const button = el('button', { type: 'button', onClick, text: 'Click' });
    button.click();
    expect(onClick).toHaveBeenCalledTimes(1);
    expect(button.hasAttribute('onclick')).toBe(false);
  });

  it('sets non-function on* values as plain attributes instead of listeners', () => {
    const div = el('div', { onCustom: 'value' });
    expect(div.getAttribute('onCustom')).toBe('value');
  });

  it('appends nested nodes, flattened arrays, strings, and numbers while skipping falsy placeholders', () => {
    const child = el('span', { text: 'inside' });
    const container = el('div', {},
      child,
      [' text ', 42],
      null,
      undefined,
      false,
      0);
    expect(container.children).toHaveLength(1);
    expect(container.firstElementChild).toBe(child);
    expect(container.textContent).toBe('inside text 420');
  });

  it('escapes HTML safely when passed via text or string children', () => {
    const node = el('div', { text: '<script>alert(1)</script>' });
    expect(node.children).toHaveLength(0);
    expect(node.textContent).toBe('<script>alert(1)</script>');

    const withChild = el('div', {}, '<b>not bold</b>');
    expect(withChild.children).toHaveLength(0);
    expect(withChild.textContent).toBe('<b>not bold</b>');
  });
});

describe('messageBox', () => {
  it('renders an info message paragraph by default', () => {
    const box = messageBox('Saved');
    expect(box.tagName).toBe('P');
    expect(box.className).toBe('message message-info');
    expect(box.textContent).toBe('Saved');
  });

  it('applies the specified kind modifier class', () => {
    const box = messageBox('Oops', 'error');
    expect(box.className).toBe('message message-error');
    expect(box.textContent).toBe('Oops');
  });
});

describe('formRow', () => {
  it('wraps a span label and input inside a label.form-row element', () => {
    const input = el('input', { type: 'text', name: 'title' });
    const row = formRow('عنوان', input);
    expect(row.tagName).toBe('LABEL');
    expect(row.className).toBe('form-row');
    expect(row.children).toHaveLength(2);
    expect(row.children[0].tagName).toBe('SPAN');
    expect(row.children[0].textContent).toBe('عنوان');
    expect(row.children[1]).toBe(input);
  });
});
