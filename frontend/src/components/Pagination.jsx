/** Previous/next controls; page is zero-based. Hidden when everything fits on one page. */
export default function Pagination({ page, totalPages, onChange }) {
  if (totalPages <= 1) {
    return null;
  }
  return (
    <nav className="pagination" aria-label="Pages">
      <button type="button" className="button-secondary" onClick={() => onChange(page - 1)} disabled={page === 0}>
        Previous
      </button>
      <span>Page {page + 1} of {totalPages}</span>
      <button type="button" className="button-secondary" onClick={() => onChange(page + 1)}
              disabled={page >= totalPages - 1}>
        Next
      </button>
    </nav>
  );
}
