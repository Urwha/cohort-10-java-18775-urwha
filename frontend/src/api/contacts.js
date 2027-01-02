import client from './client';

export const PAGE_SIZE = 10;

/** One page of the user's contacts: { content, page, size, totalElements, totalPages }. */
export async function listContacts({ search, page, sort }, signal) {
  const { data } = await client.get('/api/contacts', {
    params: { search: search || undefined, page, size: PAGE_SIZE, sort },
    signal,
  });
  return data;
}

export async function deleteContact(id) {
  await client.delete(`/api/contacts/${id}`);
}
