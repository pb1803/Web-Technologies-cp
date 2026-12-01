import React from 'react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { App } from '../main.jsx';

const stats = { total: 1, pending: 0, inProgress: 0, awaitingReview: 1, completed: 0, overdue: 0 };
const task = {
  id: 5,
  title: 'Review task',
  description: 'Test task details',
  assignee: { id: 22, name: 'Employee', email: 'employee@example.test', role: 'EMPLOYEE', active: true },
  createdBy: { id: 11, name: 'Manager', email: 'manager@example.test', role: 'MANAGER', active: true },
  priority: 'MEDIUM',
  status: 'IN_REVIEW',
  dueDate: null,
};

function response(body, status = 200) {
  return { ok: status >= 200 && status < 300, status, json: async () => body };
}

function setupFetch({ role = 'EMPLOYEE', authError = false } = {}) {
  const requests = [];
  const visibleTask = role === 'EMPLOYEE' ? { ...task, status: 'IN_PROGRESS' } : task;
  const fetchMock = vi.fn(async (url, options = {}) => {
    requests.push({ url: String(url), options });
    if (String(url).endsWith('/auth/login')) {
      if (authError) return response({ error: 'Invalid email or password' }, 401);
      return response({ token: 'test-token', user: { id: role === 'MANAGER' ? 11 : 22, name: role === 'MANAGER' ? 'Manager' : 'Employee', email: `${role.toLowerCase()}@example.test`, role, active: true } });
    }
    if (String(url).endsWith('/auth/register')) return response({ token: 'test-token', user: { id: 33, name: 'New Employee', email: 'new@example.test', role: 'EMPLOYEE', active: true } }, 201);
    if (String(url).includes('/dashboard/stats')) return response(stats);
    if (String(url).includes('/tasks?')) return response([visibleTask]);
    if (String(url).endsWith('/tasks/5')) return response(visibleTask);
    if (String(url).endsWith('/tasks/5/comments') && options.method === 'POST') return response({ id: 90, body: JSON.parse(options.body).body });
    if (String(url).endsWith('/tasks/5/comments')) return response([]);
    if (String(url).endsWith('/tasks/5/activity')) return response([]);
    if (String(url).endsWith('/tasks/5/status')) return response({ ...visibleTask, status: JSON.parse(options.body).status });
    return response({});
  });
  vi.stubGlobal('fetch', fetchMock);
  return { requests, fetchMock };
}

async function signIn(selectedRole = 'Employee') {
  if (selectedRole !== 'Employee') fireEvent.click(screen.getByRole('tab', { name: selectedRole }));
  fireEvent.change(screen.getByLabelText('Work email'), { target: { value: 'person@example.test' } });
  fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'password123' } });
  fireEvent.click(screen.getByRole('button', { name: /sign in/i }));
  await screen.findByText(/Good (morning|afternoon|evening)/);
}

async function openReviewTask() {
  fireEvent.click(screen.getAllByRole('link', { name: /my tasks/i })[0]);
  fireEvent.click(await screen.findByRole('link', { name: /review task/i }));
  await screen.findByText('Test task details');
}

describe('WorkPilot frontend', () => {
  beforeEach(() => window.history.pushState({}, '', '/login'));

  it('redirects protected routes to login when no in-memory token exists', async () => {
    setupFetch();
    window.history.pushState({}, '', '/tasks');
    render(<App />);
    expect(await screen.findByRole('heading', { name: 'Employee Login' })).toBeInTheDocument();
  });

  it('shows API authentication errors on the login form', async () => {
    setupFetch({ authError: true });
    render(<App />);
    fireEvent.change(screen.getByLabelText('Work email'), { target: { value: 'person@example.test' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'wrong-password' } });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
  });

  it('offers three role choices and updates the login heading', () => {
    setupFetch();
    render(<App />);
    expect(screen.getByRole('tablist', { name: 'Choose login role' })).toBeInTheDocument();
    expect(screen.getAllByRole('tab')).toHaveLength(3);
    expect(screen.getByRole('heading', { name: 'Employee Login' })).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Manager' }));
    expect(screen.getByRole('heading', { name: 'Manager Login' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Manager' })).toHaveAttribute('aria-selected', 'true');
    expect(screen.getByText(/An administrator can create or promote an account through People/)).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Admin' }));
    expect(screen.getByRole('heading', { name: 'Admin Login' })).toBeInTheDocument();
    expect(screen.getByText(/separate test environment/)).toBeInTheDocument();
  });

  it('accepts login only when the returned role matches the selected option', async () => {
    const { requests } = setupFetch({ role: 'MANAGER' });
    render(<App />);
    await signIn('Manager');
    const loginRequest = requests.find((request) => request.url.endsWith('/auth/login'));
    expect(JSON.parse(loginRequest.options.body)).toEqual({ email: 'person@example.test', password: 'password123', role: 'MANAGER' });
    expect(await screen.findByText(/Good (morning|afternoon|evening)/)).toBeInTheDocument();
  });

  it('does not enter the app when an employee selects Manager login', async () => {
    setupFetch({ role: 'EMPLOYEE' });
    render(<App />);
    fireEvent.click(screen.getByRole('tab', { name: 'Manager' }));
    fireEvent.change(screen.getByLabelText('Work email'), { target: { value: 'person@example.test' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByRole('alert')).toHaveTextContent(/does not have Manager access/);
    expect(screen.queryByText(/Good (morning|afternoon|evening)/)).not.toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Manager Login' })).toBeInTheDocument();
  });

  it('keeps an admin-only route inaccessible when Admin login is unauthorized', async () => {
    setupFetch({ role: 'ADMIN', authError: true });
    render(<App />);
    fireEvent.click(screen.getByRole('tab', { name: 'Admin' }));
    fireEvent.change(screen.getByLabelText('Work email'), { target: { value: 'person@example.test' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'wrong-password' } });
    fireEvent.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
    expect(screen.queryByRole('heading', { name: 'People' })).not.toBeInTheDocument();
    expect(screen.getByText(/If none exists, use the documented first-admin setup/)).toBeInTheDocument();
  });

  it('registers without a role field, then logout clears the session', async () => {
    const { requests } = setupFetch();
    window.history.pushState({}, '', '/register');
    render(<App />);
    fireEvent.change(screen.getByLabelText('Full name'), { target: { value: 'New Employee' } });
    fireEvent.change(screen.getByLabelText('Work email'), { target: { value: 'new@example.test' } });
    fireEvent.change(screen.getByLabelText('Password'), { target: { value: 'password123' } });
    fireEvent.click(screen.getByRole('button', { name: /create account/i }));
    await screen.findByText(/Good (morning|afternoon|evening)/);
    const registration = requests.find((request) => request.url.endsWith('/auth/register'));
    expect(JSON.parse(registration.options.body)).toEqual({ name: 'New Employee', email: 'new@example.test', password: 'password123' });
    fireEvent.click(screen.getByTitle('Sign out'));
    expect(await screen.findByRole('heading', { name: 'Employee Login' })).toBeInTheDocument();
  });

  it('hides employee review controls and submits the allowed review transition', async () => {
    const { requests } = setupFetch({ role: 'EMPLOYEE' });
    render(<App />);
    await signIn();
    await openReviewTask();
    expect(screen.queryByRole('button', { name: 'Approve task' })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Request changes' })).not.toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /create task/i })).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Submit for review' }));
    await waitFor(() => expect(requests.some((request) => request.url.endsWith('/tasks/5/status') && JSON.parse(request.options.body).status === 'IN_REVIEW')).toBe(true));
  });

  it('shows review actions to managers and sends approval through the API', async () => {
    const { requests } = setupFetch({ role: 'MANAGER' });
    render(<App />);
    await signIn('Manager');
    expect(screen.getByRole('link', { name: /create task/i })).toBeInTheDocument();
    expect(screen.queryByRole('link', { name: /people/i })).not.toBeInTheDocument();
    await openReviewTask();
    fireEvent.click(screen.getByRole('button', { name: 'Approve task' }));
    await waitFor(() => expect(requests.some((request) => request.url.endsWith('/tasks/5/status') && JSON.parse(request.options.body).status === 'DONE')).toBe(true));
  });

  it('shows user management navigation to admins', async () => {
    setupFetch({ role: 'ADMIN' });
    render(<App />);
    await signIn('Admin');
    expect(screen.getByRole('link', { name: /create task/i })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /people/i })).toBeInTheDocument();
  });

  it('posts task comments and refreshes task details', async () => {
    const { requests } = setupFetch({ role: 'EMPLOYEE' });
    render(<App />);
    await signIn();
    await openReviewTask();
    fireEvent.change(screen.getByRole('textbox', { name: 'Write a comment' }), { target: { value: 'Progress update' } });
    fireEvent.click(screen.getByRole('button', { name: 'Send' }));
    await waitFor(() => expect(requests.some((request) => request.url.endsWith('/tasks/5/comments') && request.options.method === 'POST' && JSON.parse(request.options.body).body === 'Progress update')).toBe(true));
  });

  it('does not restore a token after a page reload', async () => {
    setupFetch();
    const first = render(<App />);
    await signIn();
    first.unmount();
    window.history.pushState({}, '', '/');
    render(<App />);
    expect(await screen.findByRole('heading', { name: 'Employee Login' })).toBeInTheDocument();
  });
});
