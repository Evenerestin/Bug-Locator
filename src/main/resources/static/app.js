const EXAMPLE = `Sorting loses part of a CASE expression

I sort a repository query with JpaSort.unsafe("CASE WHEN u.active = true AND u.age > 18 THEN 0 ELSE 1 END").
The generated HQL only contains the first condition, everything after AND is missing.

Expected: the ORDER BY clause keeps the whole condition.`;

const byId = id => document.getElementById(id);
const status = byId('status');
let project;
let commit;
let current; // The report and places that the visible results belong to.
let history = [];

function element(tag, properties = {}, ...children) {
  const node = Object.assign(document.createElement(tag), properties);
  node.append(...children);
  return node;
}

async function api(path, body) {
  let response;
  try {
    response = await fetch(`/api/${path}`, body && {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(body),
    });
  } catch {
    throw new Error('The application is not running.');
  }
  const data = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(data.detail || `The request failed (${response.status}).`);
  return data;
}

async function waitForIndex() {
  try {
    const state = await api('status');
    project = state.project;
    commit = state.commit;
    status.classList.toggle('problem', Boolean(state.problem));
    if (state.ready) {
      status.textContent = `${project} at ${commit.slice(0, 9)}, ${state.places.toLocaleString('en')} methods and types`;
      byId('find').disabled = false;
      return;
    }
    status.textContent = state.problem || `Indexing ${project}. The first time takes a few minutes.`;
    if (state.problem) return;
  } catch (error) {
    status.textContent = error.message;
    status.classList.add('problem');
  }
  setTimeout(waitForIndex, 2000);
}

/** Runs one request for a button, and shows a problem in the given element. */
async function busy(button, output, waiting, action) {
  button.disabled = true;
  output.classList.remove('error');
  output.textContent = waiting;
  try {
    await action();
  } catch (error) {
    output.textContent = error.message;
    output.classList.add('error');
  } finally {
    button.disabled = false;
  }
}

function showCitation(citation) {
  document.querySelectorAll('.cited').forEach(line => line.classList.remove('cited'));
  let first;
  for (const code of document.querySelectorAll('.code')) {
    if (code.dataset.path !== citation.path) continue;
    for (const line of code.children) {
      const number = Number(line.dataset.line);
      if (number >= citation.from && number <= citation.to) {
        line.classList.add('cited');
        first ??= line;
      }
    }
  }
  if (first) {
    first.closest('details').open = true;
    first.scrollIntoView({ block: 'center' });
  }
}

/** Turns valid citations into links to the code, and crosses out the others. */
function renderAnswer(output, answer) {
  output.textContent = '';
  let position = 0;
  for (const citation of answer.citations) {
    const at = answer.text.indexOf(citation.text, position);
    output.append(answer.text.slice(position, at));
    output.append(citation.valid
      ? element('button', { type: 'button', textContent: citation.text, onclick: () => showCitation(citation) })
      : element('s', { textContent: citation.text, title: 'The model was not shown these lines' }));
    position = at + citation.text.length;
  }
  output.append(answer.text.slice(position));
}

function renderPlace(path, place, open) {
  const code = element('div', { className: 'code', tabIndex: 0 });
  code.dataset.path = path;
  code.setAttribute('role', 'region');
  code.setAttribute('aria-label', `Code of ${place.name}`);
  for (const line of place.lines) {
    const row = element('div', { textContent: line.text });
    row.dataset.line = line.number;
    code.append(row);
  }
  const answer = element('p', { className: 'answer', hidden: true });
  const report = current.report;
  const explain = element('button', { type: 'button', className: 'quiet', textContent: 'Explain' });
  explain.onclick = () => {
    answer.hidden = false;
    busy(explain, answer, 'The local model is reading the code…', async () =>
      renderAnswer(answer, await api('explain', { report, place: place.id })));
  };
  const link = element('a', {
    textContent: 'Open on GitHub',
    href: `https://github.com/${project}/blob/${commit}/${path}#L${place.startLine}-L${place.endLine}`,
    target: '_blank',
    rel: 'noopener',
  });
  return element('details', { open },
    element('summary', { textContent: `${place.name}, lines ${place.startLine}-${place.endLine}` }),
    code,
    element('div', { className: 'place-actions' }, explain, link, answer));
}

/** A method says more about a bug than the outline of its class. */
function chatPlace(file) {
  return (file.places.find(place => place.kind === 'METHOD') ?? file.places[0]).id;
}

function renderResults(files) {
  if (!files.length) {
    byId('results').replaceChildren(element('p', { className: 'empty', textContent: 'Nothing found. Add more detail to the report.' }));
    return;
  }
  byId('results').replaceChildren(element('ol', {}, ...files.map((file, i) => element('li', { className: 'file' },
    element('header', {},
      element('h2', { textContent: `${i + 1}. ${file.path.split('/').pop()}` }),
      element('div', { className: 'path', textContent: file.path })),
    ...file.places.map((place, j) => renderPlace(file.path, place, i === 0 && j === 0))))));
}

byId('example').onclick = () => {
  byId('report').value = EXAMPLE;
  byId('report').focus();
};

byId('locate').onsubmit = event => {
  event.preventDefault();
  const report = byId('report').value;
  const waiting = element('p', { className: 'empty' });
  byId('results').replaceChildren(waiting);
  byId('chat').hidden = true;
  busy(byId('find'), waiting, 'Searching…', async () => {
    const files = await api('locate', { report });
    current = { report, places: files.map(chatPlace) };
    history = [];
    byId('messages').replaceChildren();
    renderResults(files);
    byId('chat').hidden = !files.length;
  });
};

byId('ask').onsubmit = event => {
  event.preventDefault();
  const question = byId('question').value.trim();
  if (!question) return;
  const asked = current;
  const output = element('p', { className: 'answer' });
  byId('messages').append(element('article', {}, element('h3', { textContent: question }), output));
  busy(event.submitter ?? byId('ask').querySelector('button'), output, 'The local model is reading the code…', async () => {
    const answer = await api('chat', { ...asked, history, question });
    renderAnswer(output, answer);
    if (asked === current) {
      history = [...history, { question, answer: answer.text.slice(0, 4000) || '-' }].slice(-3);
      byId('question').value = '';
    }
  });
};

waitForIndex();
