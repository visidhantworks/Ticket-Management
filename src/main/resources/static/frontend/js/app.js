const state = {
  token: localStorage.getItem('tm_token'),
  role: localStorage.getItem('tm_role'),
  email: localStorage.getItem('tm_email')
};

const navigation = {
  REQUESTOR: [['home', 'Overview'], ['tickets', 'My Tickets'], ['create', 'Create Ticket']],
  SUPPORT_ENGINEER: [['home', 'Overview'], ['assigned', 'Assigned Tickets']],
  ADMIN: [['home', 'Overview'], ['all', 'All Tickets'], ['users', 'Support Engineers'],
    ['performance', 'Performance'], ['create-user', 'Create User']]
};
const ticketPaths = {
  REQUESTOR: '/api/tickets',
  SUPPORT_ENGINEER: '/api/support/tickets',
  ADMIN: '/api/admin/tickets'
};
const ticketStatuses = ['OPEN', 'IN_PROGRESS', 'RESOLVED', 'CLOSED'];
const ticketPriorities = ['LOW', 'MEDIUM', 'HIGH'];
const csrfSafeMethods = new Set(['GET', 'HEAD', 'OPTIONS', 'TRACE']);
const $ = id => document.getElementById(id);

function element(tag, className = '', text = '') {
  const node = document.createElement(tag);
  node.className = className;
  node.textContent = text ?? '';
  return node;
}

function button(text, onClick, className = 'small-btn') {
  const control = element('button', className, text);
  control.type = 'button';
  control.addEventListener('click', onClick);
  return control;
}

function panel(title, ...children) {
  const section = element('div', 'panel');
  const heading = element('div', 'panel-head');
  heading.append(element('h3', '', title));
  section.append(heading, ...children);
  return section;
}

let toastTimer;
let csrfRequest;

function showToast(message) {
  const toast = $('toast');
  toast.textContent = message;
  toast.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => toast.classList.remove('show'), 2800);
}

async function api(path, { method = 'GET', body } = {}) {
  const headers = new Headers();
  if (state.token) {
    headers.set('Authorization', 'Bearer ' + state.token);
  }

  let payload;
  if (body !== undefined) {
    headers.set('Content-Type', 'application/json');
    payload = JSON.stringify(body);
  }

  const requiresCsrf = !csrfSafeMethods.has(method);
  if (requiresCsrf) {
    csrfRequest ??= api('/api/auth/csrf').catch(error => {
      csrfRequest = undefined;
      throw error;
    });
    const { headerName, token } = await csrfRequest;
    headers.set(headerName, token);
  }

  const response = await fetch(path, { method, headers, body: payload });
  const text = await response.text();
  const contentType = response.headers.get('content-type') ?? '';
  let data = text;
  if (text && contentType.includes('json')) {
    data = JSON.parse(text);
  }

  if (!response.ok) {
    if (requiresCsrf && response.status === 403) {
      csrfRequest = undefined;
    }
    const message = typeof data === 'string' ? data : data?.message ?? data?.error;
    throw new Error(message || 'Request failed (' + response.status + ')');
  }
  return data;
}

function setSession(data, email) {
  state.token = data.token;
  state.role = data.role;
  state.email = email;
  localStorage.setItem('tm_token', state.token);
  localStorage.setItem('tm_role', state.role);
  localStorage.setItem('tm_email', state.email);
}

async function logout() {
  const signOut = api('/api/auth/logout', { method: 'POST' });
  localStorage.removeItem('tm_token');
  localStorage.removeItem('tm_role');
  localStorage.removeItem('tm_email');
  state.token = null;
  state.role = null;
  state.email = null;
  $('ticketModal')?.remove();
  $('solvedTicketsModal')?.remove();
  $('appScreen').classList.add('hidden');
  $('loginScreen').classList.remove('hidden');
  $('loginForm').reset();
  try {
    await signOut;
  } catch {
    showToast('Server sign-out could not be confirmed.');
  }
}

function navigate(page, options) {
  const items = navigation[state.role];
  const buttons = items.map(([id, label]) => {
    const control = button('', () => navigate(id), 'nav-btn');
    control.classList.toggle('active', id === page);
    control.append('▸ ', element('span', '', label));
    return control;
  });
  $('sidebarNav').replaceChildren(...buttons);
  $('pageTitle').textContent = items.find(([id]) => id === page)?.[1] ?? 'Dashboard';
  return pages[page](options);
}

function startApp() {
  $('loginScreen').classList.add('hidden');
  $('appScreen').classList.remove('hidden');
  $('userEmail').textContent = state.email;
  $('userRole').textContent = state.role;
  $('userInitial').textContent = state.email.charAt(0).toUpperCase();
  return navigate('home');
}

function statCards(values) {
  const container = element('div', 'stats');
  for (const [label, count] of values) {
    const card = element('div', 'stat');
    card.append(element('span', '', label), element('strong', '', count));
    container.append(card);
  }
  return container;
}

function table(headings, rows) {
  const wrapper = element('div', 'table-wrap');
  const tableElement = element('table', 'table');
  const header = tableElement.createTHead().insertRow();
  for (const label of headings) {
    const heading = element('th', '', label);
    heading.scope = 'col';
    header.append(heading);
  }
  const body = tableElement.createTBody();
  for (const values of rows) {
    const row = body.insertRow();
    for (const value of values) {
      row.insertCell().append(value);
    }
  }
  wrapper.append(tableElement);
  return wrapper;
}

function badge(value) {
  const label = element('span', 'badge', value);
  if (ticketStatuses.includes(value) || ticketPriorities.includes(value)) {
    label.classList.add(value);
  }
  return label;
}

function ticketTable(tickets, action = 'View', emptyText = 'No tickets found.') {
  if (tickets.length === 0) {
    return element('div', 'empty', emptyText);
  }
  const rows = tickets.map(ticket => [
    '#' + ticket.id,
    element('strong', '', ticket.title),
    ticket.bankingClient,
    badge(ticket.priority),
    badge(ticket.status),
    button(action, () => viewTicket(ticket.id))
  ]);
  return table(['ID', 'Title', 'Client', 'Priority', 'Status', 'Action'], rows);
}

async function loadPageData(request, retry = () => navigate('home')) {
  const content = $('pageContent');
  const token = state.token;
  const loading = element('div', 'loading', 'Loading...');
  content.replaceChildren(loading);
  const isCurrent = () => token === state.token && content.firstElementChild === loading;

  try {
    const data = await request();
    return isCurrent() ? data : null;
  } catch (error) {
    if (isCurrent()) {
      const errorPanel = panel('Dashboard could not load',
        element('p', '', error.message), button('Retry', retry));
      errorPanel.classList.add('error');
      content.replaceChildren(errorPanel);
    }
    return null;
  }
}

function ticketCount(tickets, status) {
  return tickets.filter(ticket => ticket.status === status).length;
}

async function requestorOverview() {
  const tickets = await loadPageData(() => api(ticketPaths.REQUESTOR));
  if (tickets === null) {
    return;
  }
  const summary = statCards([
    ['My tickets', tickets.length],
    ['Open', ticketCount(tickets, 'OPEN')],
    ['In progress', ticketCount(tickets, 'IN_PROGRESS')],
    ['Resolved', ticketCount(tickets, 'RESOLVED')]
  ]);
  const recent = panel('Recent tickets', ticketTable(tickets.slice(0, 8)));
  recent.firstElementChild.append(button('+ New ticket', () => navigate('create'), 'small-btn primary'));
  $('pageContent').replaceChildren(summary, recent);
}

async function supportOverview() {
  const result = await loadPageData(() => Promise.all([
    api(ticketPaths.SUPPORT_ENGINEER), api('/api/support/tickets/open')
  ]));
  if (result === null) {
    return;
  }
  const [assigned, open] = result;
  const summary = statCards([
    ['Assigned', assigned.length],
    ['Open', ticketCount(assigned, 'OPEN')],
    ['In progress', ticketCount(assigned, 'IN_PROGRESS')],
    ['Open queue', open.length]
  ]);
  $('pageContent').replaceChildren(summary, panel('Assigned tickets', ticketTable(assigned.slice(0, 8))));
}

async function adminOverview() {
  const dashboard = await loadPageData(() => api('/api/admin/dashboard'));
  if (dashboard === null) {
    return;
  }
  const summary = statCards([
    ['All tickets', dashboard.totalTickets],
    ['Open', dashboard.openTickets],
    ['In progress', dashboard.inProgressTickets],
    ['Support engineers', dashboard.supportEngineers]
  ]);
  $('pageContent').replaceChildren(summary, panel('Latest tickets', ticketTable(dashboard.latestTickets)));
}

const overviews = { REQUESTOR: requestorOverview, SUPPORT_ENGINEER: supportOverview, ADMIN: adminOverview };

async function showTicketList(title, path, canCreate = false) {
  const tickets = await loadPageData(() => api(path));
  if (tickets !== null) {
    const list = panel(title, ticketTable(tickets));
    if (canCreate) {
      list.firstElementChild.append(button('+ Create ticket', () => navigate('create'), 'small-btn primary'));
    }
    $('pageContent').replaceChildren(list);
  }
}

async function showAdminTickets(cursors = [null]) {
  const cursor = cursors.at(-1);
  const query = cursor === null ? '' : '?' + new URLSearchParams({ before: cursor });
  const page = await loadPageData(() => api('/api/admin/tickets/page' + query), () => navigate('all', cursors));
  if (page === null) {
    return;
  }

  const list = panel('All Tickets', ticketTable(page.tickets));
  const hasPrevious = cursors.length > 1;
  const hasNext = page.nextBefore != null;
  if (hasPrevious || hasNext) {
    const pagination = element('nav', 'ticket-pagination');
    pagination.setAttribute('aria-label', 'Ticket pages');
    const previous = button('Previous', () => navigate('all', cursors.slice(0, -1)));
    previous.disabled = !hasPrevious;
    const next = button('Next', () => navigate('all', [...cursors, page.nextBefore]));
    next.disabled = !hasNext;
    pagination.append(previous, element('span', '', 'Page ' + cursors.length), next);
    list.append(pagination);
  }
  $('pageContent').replaceChildren(list);
}

function field(id, label, control) {
  const group = element('div');
  const caption = element('label', 'form-label', label);
  caption.htmlFor = id;
  control.id = id;
  control.classList.add('form-control');
  group.append(caption, control);
  return group;
}

function input(name, type = 'text', properties = {}) {
  return Object.assign(element('input'), { name, type, required: true }, properties);
}

function select(name, options, selected) {
  const control = element('select');
  control.name = name;
  for (const [value, label] of options) {
    const option = element('option', '', label);
    option.value = value;
    control.append(option);
  }
  if (selected !== undefined) {
    control.value = selected;
  }
  return control;
}

function onSubmit(form, submit) {
  form.addEventListener('submit', async event => {
    event.preventDefault();
    const submitter = event.submitter;
    if (submitter) {
      submitter.disabled = true;
    }
    try {
      await submit(Object.fromEntries(new FormData(form)));
    } catch (error) {
      showToast(error.message);
    } finally {
      if (submitter) {
        submitter.disabled = false;
      }
    }
  });
}

function submitButton(label) {
  const control = element('button', 'primary-btn', label);
  control.type = 'submit';
  return control;
}

function showCreateTicket() {
  const form = element('form', 'form-grid');
  const description = Object.assign(element('textarea'), { name: 'description', rows: 5, required: true });
  const descriptionField = field('ticketDescription', 'Description', description);
  descriptionField.classList.add('full-span');
  const submit = element('div', 'full-span');
  submit.append(submitButton('Create Ticket'));

  const categories = ['LOGIN', 'PAYMENT', 'ACCOUNT', 'TECHNICAL', 'OTHER'];
  form.append(
    field('bankingClientId', 'Banking Client ID', input('bankingClientId', 'number')),
    field('ticketTitle', 'Title', input('title')),
    descriptionField,
    field('ticketCategory', 'Category', select('category', categories.map(value => [value, value]))),
    field('ticketPriority', 'Priority', select('priority', ticketPriorities.map(value => [value, value]), 'MEDIUM')),
    field('ticketAttachment', 'Attachment', input('attachment', 'text', { required: false, placeholder: 'Optional URL/path' })),
    submit
  );
  onSubmit(form, async data => {
    await api('/api/tickets', {
      method: 'POST', body: { ...data, bankingClientId: Number(data.bankingClientId) }
    });
    showToast('Ticket created');
    await navigate('tickets');
  });
  $('pageContent').replaceChildren(panel('Create Ticket', form));
}

function createUserForm(title, prefix, path) {
  const form = element('form', 'user-form');
  form.append(
    field(prefix + 'Name', 'Name', input('name')),
    field(prefix + 'Email', 'Email', input('email', 'email')),
    field(prefix + 'Password', 'Password', input('password', 'password', { minLength: 6, autocomplete: 'new-password' })),
    submitButton(title)
  );
  onSubmit(form, async data => {
    await api(path, { method: 'POST', body: data });
    form.reset();
    showToast('User created successfully');
  });
  return panel(title, form);
}

function showCreateUsers() {
  const grid = element('div', 'grid-2');
  grid.append(
    createUserForm('Create Requestor', 'requestor', '/api/admin/users/requestor'),
    createUserForm('Create Support Engineer', 'support', '/api/admin/users/support')
  );
  $('pageContent').replaceChildren(grid);
}

function listItem(title, ...lines) {
  const item = element('div', 'list-item');
  item.append(element('strong', '', title), ...lines.map(line => element('p', '', line)));
  return item;
}

async function showEngineers() {
  const engineers = await loadPageData(() => api('/api/admin/users/support'));
  if (engineers === null) {
    return;
  }
  const list = element('div', 'list');
  const items = engineers.map(engineer => listItem(engineer.name, engineer.email));
  if (items.length === 0) {
    items.push(element('div', 'empty', 'No support engineers found.'));
  }
  list.append(...items);
  $('pageContent').replaceChildren(panel('Support Engineers', list));
}

async function showPerformance() {
  const engineers = await loadPageData(() => api('/api/admin/support/performance'));
  if (engineers === null) {
    return;
  }

  const rows = engineers.map(engineer => [
    element('strong', '', engineer.name),
    String(engineer.pendingTickets),
    String(engineer.attendedTickets),
    button('View Solved Tickets', () => viewSolvedTickets(engineer))
  ]);
  const results = rows.length
    ? table(['Engineer', 'Pending', 'Attended', 'Action'], rows)
    : element('div', 'empty', 'No data');
  $('pageContent').replaceChildren(panel('Support Performance', results));
}

const pages = {
  home: () => overviews[state.role](),
  tickets: () => showTicketList('My Tickets', '/api/tickets/my-tickets', true),
  assigned: () => showTicketList('Assigned Tickets', ticketPaths.SUPPORT_ENGINEER),
  all: showAdminTickets,
  create: showCreateTicket,
  users: showEngineers,
  performance: showPerformance,
  'create-user': showCreateUsers
};

function openModal(id, title, ...contents) {
  $(id)?.remove();
  const modal = element('div', 'modal');
  modal.id = id;
  modal.setAttribute('role', 'dialog');
  modal.setAttribute('aria-modal', 'true');
  const card = element('div', 'modal-card');
  const header = element('div', 'modal-head');
  const heading = element('h3', '', title);
  heading.id = id + 'Title';
  modal.setAttribute('aria-labelledby', heading.id);
  const close = button('✕', () => modal.remove(), 'close');
  close.setAttribute('aria-label', 'Close dialog');
  header.append(heading, close);
  card.append(header, ...contents);
  modal.append(card);
  document.body.append(modal);
  close.focus();
}

function supportActions(id, path) {
  const statusButtons = element('div', 'action-row');
  for (const status of ticketStatuses) {
    statusButtons.append(button(status, async () => {
      try {
        await api(path + '/status', { method: 'POST', body: { status } });
        showToast('Status updated');
        $('ticketModal')?.remove();
        await navigate('assigned');
      } catch (error) {
        showToast(error.message);
      }
    }));
  }

  const form = element('form', 'user-form');
  const comment = Object.assign(element('textarea'), {
    name: 'comment', rows: 4, required: true, placeholder: 'Write a comment for this ticket...'
  });
  form.append(field('ticketComment', 'Comment', comment), submitButton('Add Comment'));
  onSubmit(form, async data => {
    const text = data.comment.trim();
    if (text) {
      await api(path + '/comments', { method: 'POST', body: { comment: text } });
      showToast('Comment added successfully');
      await viewTicket(id);
    }
  });
  return [panel('Update status', statusButtons), panel('Add comment', form)];
}

function adminActions(path, engineers) {
  const options = [['', 'Select support engineer']];
  for (const engineer of engineers) {
    options.push([engineer.id, engineer.name + ' — ' + engineer.email]);
  }
  const engineerSelect = select('supportEngineerId', options);
  const assignment = element('div', 'form-grid');
  const engineerField = field('engineerSelect', 'Support Engineer', engineerSelect);
  engineerField.classList.add('full-span');
  assignment.append(
    engineerField,
    button('Assign', () => assignTicket(path, engineerSelect, false), 'small-btn primary'),
    button('Reassign', () => assignTicket(path, engineerSelect, true))
  );
  return panel('Ticket assignment', assignment);
}

async function assignTicket(path, engineerSelect, reassign) {
  if (!engineerSelect.value) {
    showToast('Please select a support engineer');
    return;
  }
  const action = reassign ? '/reassign' : '/assign';
  try {
    await api(path + action, { method: 'POST', body: { supportEngineerId: Number(engineerSelect.value) } });
    showToast(reassign ? 'Ticket reassigned successfully' : 'Ticket assigned successfully');
    $('ticketModal')?.remove();
    $('solvedTicketsModal')?.remove();
    await navigate('all');
  } catch (error) {
    showToast(error.message);
  }
}

async function getTicketHistory(path, role) {
  try {
    return await api(path + '/history');
  } catch (error) {
    if (role !== 'REQUESTOR') {
      throw error;
    }
    return [];
  }
}

async function viewTicket(id) {
  const { role, token } = state;
  const path = ticketPaths[role] + '/' + encodeURIComponent(id);
  try {
    const [ticket, history, comments, engineers] = await Promise.all([
      api(path),
      getTicketHistory(path, role),
      role === 'REQUESTOR' ? api(path + '/comments') : [],
      role === 'ADMIN' ? api('/api/admin/users/support') : []
    ]);
    if (token !== state.token) {
      return;
    }

    const details = element('div', 'panel');
    const badges = element('p');
    badges.append(badge(ticket.priority), ' ', badge(ticket.status));
    details.append(
      element('p', '', ticket.description),
      badges,
      element('p', 'muted', 'Client: ' + ticket.bankingClient + ' · Category: ' + ticket.category)
    );
    const sections = [details];
    if (role === 'ADMIN') {
      sections.push(adminActions(path, engineers));
    } else if (role === 'SUPPORT_ENGINEER') {
      sections.push(...supportActions(id, path));
    }
    if (comments.length) {
      sections.push(panel('Comments',
        ...comments.map(comment => listItem(comment.supportEngineer, comment.comment))));
    }
    if (history.length) {
      sections.push(panel('History', ...history.map(entry =>
        listItem(entry.action + ' · ' + entry.performedBy, entry.details + ' · ' + entry.createdAt))));
    }
    openModal('ticketModal', '#' + ticket.id + ' · ' + ticket.title, ...sections);
  } catch (error) {
    showToast(error.message);
  }
}

async function viewSolvedTickets(engineer) {
  const token = state.token;
  try {
    const tickets = await api('/api/admin/support/' + encodeURIComponent(engineer.id) + '/solved-tickets');
    if (token === state.token) {
      const results = ticketTable(tickets, 'View History', 'No solved tickets found for this engineer.');
      openModal('solvedTicketsModal', 'Solved Tickets · ' + engineer.name, results);
    }
  } catch (error) {
    showToast(error.message);
  }
}

$('logoutBtn').addEventListener('click', logout);
$('togglePassword').addEventListener('click', () => {
  const password = $('password');
  const show = password.type === 'password';
  password.type = show ? 'text' : 'password';
  $('togglePassword').textContent = show ? 'Hide' : 'Show';
});

$('loginForm').addEventListener('submit', async event => {
  event.preventDefault();
  const loginError = $('loginError');
  const loginButton = $('loginBtn');
  loginError.textContent = '';
  loginButton.disabled = true;
  loginButton.textContent = 'Signing in...';
  try {
    const email = $('email').value.trim();
    const data = await api('/api/auth/login', { method: 'POST', body: { email, password: $('password').value } });
    setSession(data, email);
    await startApp();
  } catch (error) {
    loginError.textContent = error.message || 'Login failed';
  } finally {
    loginButton.disabled = false;
    loginButton.textContent = 'Sign in';
  }
});

if (state.token && Object.hasOwn(navigation, state.role) && state.email) {
  startApp();
}
