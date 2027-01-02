import { useCallback, useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';
import { deleteContact, listContacts } from '../api/contacts';
import { errorMessage } from '../api/errors';
import ConfirmDialog from '../components/ConfirmDialog';
import Pagination from '../components/Pagination';

const SORT_OPTIONS = [
  { value: 'firstName', label: 'First name' },
  { value: 'lastName', label: 'Last name' },
  { value: 'createdAt,desc', label: 'Newest first' },
];
const DEFAULT_SORT = SORT_OPTIONS[0].value;

const fullName = (contact) => [contact.firstName, contact.lastName].filter(Boolean).join(' ');

/** First value, plus how many more there are, e.g. "a@b.com +1". */
function firstWithCount(values) {
  if (values.length === 0) {
    return '—';
  }
  return values.length > 1 ? `${values[0]} +${values.length - 1}` : values[0];
}

/** Search, sort and page live in the URL, so reload, back/forward and shared links keep them. */
export default function ContactsPage() {
  const [params, setParams] = useSearchParams();
  const search = params.get('search') ?? '';
  const page = Math.max(0, Number.parseInt(params.get('page'), 10) || 0);
  const sort = SORT_OPTIONS.some((option) => option.value === params.get('sort')) ? params.get('sort') : DEFAULT_SORT;

  // A response is shown only while the URL still asks for it, so old rows never sit next to a
  // new search's loading state or error. A reload after a delete keeps the rows until it finishes.
  const query = JSON.stringify([search, page, sort]);
  const [loaded, setLoaded] = useState({ query: null, data: null, error: null });
  const { data: result, error } = loaded.query === query ? loaded : {};
  const [toDelete, setToDelete] = useState(null);
  const [reloadKey, setReloadKey] = useState(0);

  /** Sets URL parameters; empty values and defaults are removed to keep the URL short. */
  const updateParams = useCallback((changes, options) => {
    setParams((current) => {
      const next = new URLSearchParams(current);
      Object.entries(changes).forEach(([key, value]) => (value ? next.set(key, value) : next.delete(key)));
      return next;
    }, options);
  }, [setParams]);

  useEffect(() => {
    const controller = new AbortController();
    listContacts({ search, page, sort }, controller.signal)
      .then((data) => {
        // e.g. the last contact on the last page was deleted: show the new last page instead,
        // replacing the history entry so Back doesn't return to the empty page
        if (data.content.length === 0 && page > 0 && data.totalPages > 0) {
          updateParams({ page: data.totalPages - 1 }, { replace: true });
          return;
        }
        setLoaded({ query, data, error: null });
      })
      .catch((err) => {
        if (!controller.signal.aborted) {
          setLoaded({ query, data: null, error: errorMessage(err) });
        }
      });
    return () => controller.abort();
  }, [query, search, page, sort, reloadKey, updateParams]);

  function handleSearch(event) {
    event.preventDefault();
    updateParams({ search: new FormData(event.target).get('search').trim(), page: '' });
  }

  async function handleDelete() {
    const { id } = toDelete;
    await deleteContact(id);
    // Close only this contact's dialog, never one opened for another contact meanwhile
    setToDelete((current) => (current?.id === id ? null : current));
    setReloadKey((key) => key + 1);
  }

  return (
    <section className="card">
      <div className="page-heading">
        <h1>Contacts</h1>
        {result && <span className="muted">{result.totalElements} total</span>}
      </div>

      <div className="toolbar">
        {/* key resets the box when the URL changes, e.g. on back/forward */}
        <form key={search} className="search-form" role="search" onSubmit={handleSearch}>
          <input type="search" name="search" defaultValue={search} maxLength={100}
                 placeholder="Search name, email or phone" aria-label="Search contacts" />
          <button type="submit">Search</button>
        </form>
        <label className="sort">
          Sort by
          <select value={sort} onChange={(event) => updateParams({
            sort: event.target.value === DEFAULT_SORT ? '' : event.target.value, page: '',
          })}>
            {SORT_OPTIONS.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
          </select>
        </label>
      </div>

      {error && <p className="form-error" role="alert">{error}</p>}
      {!result && !error && <p className="muted">Loading…</p>}
      {result?.content.length === 0 && (
        <p className="empty">{search ? `No contacts match "${search}".` : 'You have no contacts yet.'}</p>
      )}

      {result?.content.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th scope="col">Name</th>
                <th scope="col">Email</th>
                <th scope="col">Phone</th>
                <th scope="col"><span className="visually-hidden">Actions</span></th>
              </tr>
            </thead>
            <tbody>
              {result.content.map((contact) => (
                <tr key={contact.id}>
                  <td>{fullName(contact)}</td>
                  <td>{firstWithCount(contact.emails.map((e) => e.email))}</td>
                  <td>{firstWithCount(contact.phones.map((p) => p.number))}</td>
                  <td className="row-actions">
                    <button type="button" className="button-secondary" onClick={() => setToDelete(contact)}
                            aria-label={`Delete ${fullName(contact)}`}>
                      Delete
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {result && (
        <Pagination page={result.page} totalPages={result.totalPages}
                    onChange={(next) => updateParams({ page: next })} />
      )}

      {toDelete && (
        <ConfirmDialog title="Delete contact" confirmLabel="Delete"
                       message={`Delete ${fullName(toDelete)}? This cannot be undone.`}
                       onConfirm={handleDelete} onClose={() => setToDelete(null)} />
      )}
    </section>
  );
}
