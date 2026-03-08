import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import axios from 'axios';
import {
  ArrowDownAZ,
  Box,
  Leaf,
  Package,
  Search,
  SlidersHorizontal,
  Sparkles,
  X,
} from 'lucide-react';

type JsonPrimitive = string | number | boolean | null;
type JsonValue = JsonPrimitive | JsonValue[] | { [key: string]: JsonValue };
type SortOptionValue =
  | 'auto'
  | 'relevance'
  | 'name-asc'
  | 'name-desc'
  | 'price-asc'
  | 'price-desc'
  | 'moq-asc'
  | 'moq-desc'
  | 'newest'
  | 'oldest';

interface Product {
  id: number;
  itemId: string;
  listing: string;
  category: string;
  form?: string;
  process?: string;
  details?: JsonValue;
  certifications?: string;
  sourcing?: string;
  pricePerKg?: number;
  moqKg?: number;
  suggestedUse?: string;
  notes?: string;
}

interface PageData {
  content: Product[];
  page?: {
    size: number;
    number: number;
    totalElements: number;
    totalPages: number;
  };
  totalElements?: number;
}

interface Filters {
  category: string;
  form: string;
  process: string;
  sourcing: string;
  certification: string;
  maxPrice: string;
  maxMoq: string;
}

const EMPTY_FILTERS: Filters = {
  category: '',
  form: '',
  process: '',
  sourcing: '',
  certification: '',
  maxPrice: '',
  maxMoq: '',
};

const FILTER_LABELS: Record<keyof Filters, string> = {
  category: 'Category',
  form: 'Form',
  process: 'Process',
  sourcing: 'Sourcing',
  certification: 'Certification',
  maxPrice: 'Max Price',
  maxMoq: 'Max MOQ',
};

const SORT_OPTIONS: Array<{
  value: SortOptionValue;
  label: string;
  helper: string;
}> = [
  { value: 'auto', label: 'Smart Default', helper: 'Relevance for search, name for browsing' },
  { value: 'relevance', label: 'Relevance', helper: 'Best semantic and keyword matches first' },
  { value: 'name-asc', label: 'Name A-Z', helper: 'Alphabetical by listing' },
  { value: 'name-desc', label: 'Name Z-A', helper: 'Reverse alphabetical by listing' },
  { value: 'price-asc', label: 'Lowest Price', helper: 'Cheapest price per kg first' },
  { value: 'price-desc', label: 'Highest Price', helper: 'Most expensive price per kg first' },
  { value: 'moq-asc', label: 'Lowest MOQ', helper: 'Lowest minimum order first' },
  { value: 'moq-desc', label: 'Highest MOQ', helper: 'Highest minimum order first' },
  { value: 'newest', label: 'Newest Added', helper: 'Most recently ingested products first' },
  { value: 'oldest', label: 'Oldest Added', helper: 'Earliest ingested products first' },
];

function hasActiveFilters(filters: Filters) {
  return Object.values(filters).some((value) => value !== '');
}

function resolveSortParams(sortValue: SortOptionValue) {
  switch (sortValue) {
    case 'relevance':
      return { sortBy: 'relevance', sortDir: 'desc' } as const;
    case 'name-asc':
      return { sortBy: 'name', sortDir: 'asc' } as const;
    case 'name-desc':
      return { sortBy: 'name', sortDir: 'desc' } as const;
    case 'price-asc':
      return { sortBy: 'price', sortDir: 'asc' } as const;
    case 'price-desc':
      return { sortBy: 'price', sortDir: 'desc' } as const;
    case 'moq-asc':
      return { sortBy: 'moq', sortDir: 'asc' } as const;
    case 'moq-desc':
      return { sortBy: 'moq', sortDir: 'desc' } as const;
    case 'newest':
      return { sortBy: 'newest', sortDir: 'desc' } as const;
    case 'oldest':
      return { sortBy: 'oldest', sortDir: 'asc' } as const;
    case 'auto':
    default:
      return {};
  }
}

function getResolvedSortLabel(sortValue: SortOptionValue, query: string) {
  if (sortValue === 'auto') {
    return query.trim() ? 'Relevance' : 'Name A-Z';
  }

  return SORT_OPTIONS.find((option) => option.value === sortValue)?.label ?? 'Smart Default';
}

function formatKeyLabel(value: string) {
  return value
    .replace(/([a-z])([A-Z])/g, '$1 $2')
    .replace(/[_-]/g, ' ')
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/\b\w/g, (char) => char.toUpperCase());
}

function stringifyJsonValue(value: JsonValue): string {
  if (value == null) {
    return '';
  }

  if (Array.isArray(value)) {
    return value.map(stringifyJsonValue).filter(Boolean).join(', ');
  }

  if (typeof value === 'object') {
    return Object.entries(value)
      .map(([key, entry]) => `${formatKeyLabel(key)} ${stringifyJsonValue(entry)}`.trim())
      .filter(Boolean)
      .join(', ');
  }

  return String(value);
}

function summarizeDetails(details?: JsonValue) {
  if (details == null) {
    return null;
  }

  if (typeof details === 'string') {
    const trimmed = details.trim();
    return trimmed && trimmed !== '{}' ? trimmed : null;
  }

  if (Array.isArray(details)) {
    const summary = details.map(stringifyJsonValue).filter(Boolean).join(' • ');
    return summary || null;
  }

  const summary = Object.entries(details)
    .map(([key, value]) => {
      const rendered = stringifyJsonValue(value);
      return rendered ? `${formatKeyLabel(key)}: ${rendered}` : '';
    })
    .filter(Boolean)
    .slice(0, 3)
    .join(' • ');

  return summary || null;
}

function truncateText(value: string, maxLength = 140) {
  return value.length > maxLength ? `${value.slice(0, maxLength - 3)}...` : value;
}

function describeProduct(product: Product) {
  const description =
    product.suggestedUse?.trim() ||
    product.notes?.trim() ||
    summarizeDetails(product.details);

  return description ? truncateText(description) : 'No description available.';
}

function splitListing(listing: string) {
  if (!listing.includes(' — ')) {
    return { title: listing, supplier: null };
  }

  const [title, supplier] = listing.split(' — ');
  return { title, supplier };
}

function splitCertifications(certifications?: string) {
  return (certifications ?? '')
    .split(',')
    .map((certification) => certification.trim())
    .filter(Boolean);
}

function App() {
  const [products, setProducts] = useState<Product[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [aiMode, setAiMode] = useState(false);
  const [totalElements, setTotalElements] = useState<number>(0);
  const [showFilters, setShowFilters] = useState(false);
  const [filters, setFilters] = useState<Filters>(EMPTY_FILTERS);
  const [appliedFilters, setAppliedFilters] = useState<Filters>(EMPTY_FILTERS);
  const [categories, setCategories] = useState<string[]>([]);
  const [sortValue, setSortValue] = useState<SortOptionValue>('auto');

  useEffect(() => {
    axios
      .get<string[]>('/api/v1/products/categories')
      .then((response) => setCategories(response.data))
      .catch(() => {
        setCategories([]);
      });
  }, []);

  const fetchProducts = useCallback(
    async (
      searchQuery = '',
      useAi = false,
      activeFilters = EMPTY_FILTERS,
      activeSort: SortOptionValue = 'auto',
    ) => {
      const trimmedQuery = searchQuery.trim();

      if (useAi && !trimmedQuery) {
        setLoading(false);
        setProducts([]);
        setTotalElements(0);
        setError('Enter a natural-language prompt to run AI search.');
        return;
      }

      setLoading(true);
      setError(null);

      try {
        const params: Record<string, string | number | undefined> = {
          size: 20,
          ...resolveSortParams(activeSort),
        };

        if (useAi) {
          params.q = trimmedQuery;
          const response = await axios.get<PageData>('/api/v1/products/ai-search', { params });
          setProducts(response.data.content ?? []);
          setTotalElements(response.data.page?.totalElements ?? response.data.totalElements ?? 0);
          return;
        }

        if (trimmedQuery) {
          params.q = trimmedQuery;
        }

        if (activeFilters.category) params.category = activeFilters.category;
        if (activeFilters.form) params.form = activeFilters.form;
        if (activeFilters.process) params.process = activeFilters.process;
        if (activeFilters.sourcing) params.sourcing = activeFilters.sourcing;
        if (activeFilters.certification) params.certification = activeFilters.certification;
        if (activeFilters.maxPrice) params.maxPrice = activeFilters.maxPrice;
        if (activeFilters.maxMoq) params.maxMoq = activeFilters.maxMoq;

        const response = await axios.get<PageData>('/api/v1/products', { params });
        setProducts(response.data.content ?? []);
        setTotalElements(response.data.page?.totalElements ?? response.data.totalElements ?? 0);
      } catch (caughtError) {
        setProducts([]);
        setTotalElements(0);

        if (axios.isAxiosError(caughtError)) {
          const detail =
            typeof caughtError.response?.data?.detail === 'string'
              ? caughtError.response.data.detail
              : null;
          setError(detail ?? 'Search failed. Check the backend and try again.');
        } else {
          setError('Search failed. Check the backend and try again.');
        }
      } finally {
        setLoading(false);
      }
    },
    [],
  );

  useEffect(() => {
    fetchProducts('', false, EMPTY_FILTERS, 'auto');
  }, [fetchProducts]);

  const activeCount = Object.values(appliedFilters).filter(Boolean).length;
  const activeSortLabel = getResolvedSortLabel(sortValue, query);

  const runCurrentSearch = useCallback(
    (nextSortValue = sortValue, nextAiMode = aiMode, nextFilters = appliedFilters) => {
      fetchProducts(query, nextAiMode, nextAiMode ? EMPTY_FILTERS : nextFilters, nextSortValue);
    },
    [aiMode, appliedFilters, fetchProducts, query, sortValue],
  );

  const handleSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    runCurrentSearch();
  };

  const handleApplyFilters = () => {
    setAppliedFilters(filters);
    fetchProducts(query, false, filters, sortValue);
  };

  const handleClearFilters = () => {
    setFilters(EMPTY_FILTERS);
    setAppliedFilters(EMPTY_FILTERS);
    fetchProducts(query, aiMode, EMPTY_FILTERS, sortValue);
  };

  const handleSortChange = (nextSortValue: SortOptionValue) => {
    setSortValue(nextSortValue);
    runCurrentSearch(nextSortValue);
  };

  const handleFilterUpdate = (key: keyof Filters, value: string) => {
    setFilters((currentFilters) => ({ ...currentFilters, [key]: value }));
  };

  const handleRemoveFilter = (key: keyof Filters) => {
    const updatedFilters = { ...appliedFilters, [key]: '' };
    setAppliedFilters(updatedFilters);
    setFilters(updatedFilters);
    fetchProducts(query, aiMode, aiMode ? EMPTY_FILTERS : updatedFilters, sortValue);
  };

  const handleModeToggle = () => {
    const nextAiMode = !aiMode;
    setAiMode(nextAiMode);
    setShowFilters(false);
    setError(null);
  };

  return (
    <div className="app-container">
      <header className="header">
        <div className="header-kicker">Ingredient Discovery Workspace</div>
        <h1>Fig AI Catalog</h1>
        <p>
          Browse supplier-ready ingredients, switch into AI search for natural-language discovery,
          and now sort results by relevance, price, MOQ, or freshness.
        </p>
      </header>

      <form
        onSubmit={handleSearch}
        className="search-container animate-fade-in"
        style={{ animationDelay: '0.1s' }}
      >
        <input
          type="text"
          className="modern-input search-input"
          placeholder={
            aiMode
              ? "Describe what you need, for example 'healthy red smoothie ingredient'"
              : 'Search by name, item ID, use case, sourcing, or certification'
          }
          value={query}
          onChange={(event) => setQuery(event.target.value)}
        />
        <button
          type="button"
          className={`modern-button filter-btn ${showFilters ? 'filter-btn-active' : ''}`}
          onClick={() => setShowFilters((current) => !current)}
          title={
            aiMode ? 'Manual filters apply only to standard catalog search.' : 'Toggle manual filters'
          }
          disabled={aiMode}
        >
          <SlidersHorizontal size={20} />
          {activeCount > 0 && <span className="filter-badge">{activeCount}</span>}
        </button>
        <button
          type="button"
          className={`modern-button mode-toggle ${aiMode ? 'mode-toggle-active' : ''}`}
          onClick={handleModeToggle}
          title="Toggle AI semantic search"
        >
          <Sparkles size={20} className={aiMode ? 'ai-sparkle' : ''} />
          {aiMode ? 'AI On' : 'AI Off'}
        </button>
        <button type="submit" className="modern-button search-submit">
          <Search size={20} />
          {aiMode ? 'Find Matches' : 'Search'}
        </button>
      </form>

      <div className="search-note-row animate-fade-in" style={{ animationDelay: '0.14s' }}>
        <p className="mode-note">
          {aiMode
            ? 'AI mode uses natural-language intent and ignores manual filters until you switch back.'
            : 'Standard mode combines exact filters, keyword matching, and the new sort controls below.'}
        </p>
      </div>

      {showFilters && !aiMode && (
        <div className="filter-panel glass-panel animate-fade-in">
          <div className="filter-panel-header">
            <span className="filter-panel-title">
              <SlidersHorizontal size={16} /> Filters
              {hasActiveFilters(appliedFilters) && <span className="filter-active-dot" />}
            </span>
            <button className="filter-close-btn" type="button" onClick={() => setShowFilters(false)}>
              <X size={16} />
            </button>
          </div>

          <div className="filter-grid">
            <div className="filter-field">
              <label className="filter-label">Category</label>
              <select
                className="modern-input filter-select"
                value={filters.category}
                onChange={(event) => handleFilterUpdate('category', event.target.value)}
              >
                <option value="">All Categories</option>
                {categories.map((category) => (
                  <option key={category} value={category}>
                    {category}
                  </option>
                ))}
              </select>
            </div>

            <div className="filter-field">
              <label className="filter-label">Form</label>
              <select
                className="modern-input filter-select"
                value={filters.form}
                onChange={(event) => handleFilterUpdate('form', event.target.value)}
              >
                <option value="">Any Form</option>
                <option value="Powder">Powder</option>
                <option value="Whole">Whole</option>
                <option value="Diced">Diced</option>
                <option value="Slices">Slices</option>
                <option value="Flakes">Flakes</option>
                <option value="Halves">Halves</option>
                <option value="Pieces">Pieces</option>
              </select>
            </div>

            <div className="filter-field">
              <label className="filter-label">Process</label>
              <select
                className="modern-input filter-select"
                value={filters.process}
                onChange={(event) => handleFilterUpdate('process', event.target.value)}
              >
                <option value="">Any Process</option>
                <option value="Freeze-Dried">Freeze-Dried</option>
                <option value="Air-Dried">Air-Dried</option>
                <option value="Sun-Dried">Sun-Dried</option>
                <option value="Infused, Dried">Infused, Dried</option>
              </select>
            </div>

            <div className="filter-field">
              <label className="filter-label">Sourcing Location</label>
              <input
                type="text"
                className="modern-input"
                placeholder="e.g. California, India"
                value={filters.sourcing}
                onChange={(event) => handleFilterUpdate('sourcing', event.target.value)}
              />
            </div>

            <div className="filter-field">
              <label className="filter-label">Certification</label>
              <input
                type="text"
                className="modern-input"
                placeholder="e.g. USDA Organic, Kosher"
                value={filters.certification}
                onChange={(event) => handleFilterUpdate('certification', event.target.value)}
              />
            </div>

            <div className="filter-field">
              <label className="filter-label">Max Price ($/kg)</label>
              <input
                type="number"
                className="modern-input"
                placeholder="e.g. 50"
                min="0"
                step="0.01"
                value={filters.maxPrice}
                onChange={(event) => handleFilterUpdate('maxPrice', event.target.value)}
              />
            </div>

            <div className="filter-field">
              <label className="filter-label">Max MOQ (kg)</label>
              <input
                type="number"
                className="modern-input"
                placeholder="e.g. 25"
                min="0"
                step="1"
                value={filters.maxMoq}
                onChange={(event) => handleFilterUpdate('maxMoq', event.target.value)}
              />
            </div>
          </div>

          <div className="filter-actions">
            <button className="modern-button filter-clear-btn" type="button" onClick={handleClearFilters}>
              Clear All
            </button>
            <button className="modern-button" type="button" onClick={handleApplyFilters}>
              Apply Filters
            </button>
          </div>
        </div>
      )}

      {!aiMode && hasActiveFilters(appliedFilters) && (
        <div className="active-filter-chips animate-fade-in">
          {(Object.entries(appliedFilters) as Array<[keyof Filters, string]>)
            .filter(([, value]) => value !== '')
            .map(([key, value]) => (
              <span key={key} className="filter-chip">
                <span className="filter-chip-label">{FILTER_LABELS[key]}</span>: {value}
                <button
                  className="filter-chip-remove"
                  type="button"
                  onClick={() => handleRemoveFilter(key)}
                >
                  <X size={12} />
                </button>
              </span>
            ))}
          <button className="filter-chip filter-chip-clear" type="button" onClick={handleClearFilters}>
            Clear all <X size={12} />
          </button>
        </div>
      )}

      {aiMode && hasActiveFilters(appliedFilters) && (
        <div className="status-banner glass-panel animate-fade-in">
          {activeCount} manual filter{activeCount === 1 ? '' : 's'} are saved but paused while AI mode is on.
        </div>
      )}

      {!loading && (
        <div className="results-toolbar glass-panel animate-fade-in">
          <div className="results-toolbar-copy">
            <div className="results-count">
              Showing {products.length} of {totalElements} result{totalElements === 1 ? '' : 's'}
            </div>
            <div className="results-context">
              {aiMode ? 'AI semantic search' : 'Catalog search'} · Sorted by {activeSortLabel}
            </div>
          </div>

          <label className="sort-control">
            <span className="sort-label">
              <ArrowDownAZ size={14} />
              Sort Results
            </span>
            <select
              className="modern-input filter-select sort-select"
              value={sortValue}
              onChange={(event) => handleSortChange(event.target.value as SortOptionValue)}
            >
              {SORT_OPTIONS.map((option) => (
                <option key={option.value} value={option.value}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
        </div>
      )}

      {error && (
        <div className="status-banner status-banner-error glass-panel animate-fade-in">
          {error}
        </div>
      )}

      {loading ? (
        <div className="product-grid">
          {[1, 2, 3, 4, 5, 6].map((item) => (
            <div
              key={item}
              className="product-card glass-panel animate-fade-in"
              style={{ animationDelay: `${item * 0.05}s` }}
            >
              <div className="product-card-header">
                <div
                  className="skeleton"
                  style={{ height: '14px', width: '30%', marginBottom: '12px' }}
                />
                <div className="skeleton" style={{ height: '24px', width: '80%' }} />
              </div>
              <div className="product-card-body">
                <div
                  className="skeleton"
                  style={{ height: '60px', width: '100%', marginBottom: '16px' }}
                />
                <div style={{ display: 'flex', gap: '8px' }}>
                  <div
                    className="skeleton"
                    style={{ height: '24px', width: '60px', borderRadius: '12px' }}
                  />
                  <div
                    className="skeleton"
                    style={{ height: '24px', width: '80px', borderRadius: '12px' }}
                  />
                </div>
              </div>
            </div>
          ))}
        </div>
      ) : products.length > 0 ? (
        <div className="product-grid">
          {products.map((product, index) => {
            const { title, supplier } = splitListing(product.listing);

            return (
              <div
                key={product.id}
                className="product-card glass-panel animate-fade-in"
                style={{ animationDelay: `${index * 0.05}s` }}
              >
                <div className="product-card-header">
                  <div className="product-category">{product.category}</div>
                  <h3 className="product-title">{title}</h3>
                  {supplier && <div className="product-company">{supplier}</div>}
                  <div className="product-meta">
                    <span className="meta-chip">
                      <Package size={14} /> {product.itemId}
                    </span>
                    {product.pricePerKg != null && (
                      <span className="meta-chip meta-price">${product.pricePerKg}/kg</span>
                    )}
                  </div>
                </div>

                <div className="product-card-body">
                  <p className="product-desc">{describeProduct(product)}</p>

                  <div className="tag-list">
                    {product.form && (
                      <span className="tag">
                        <Box size={12} className="tag-icon" />
                        {product.form}
                      </span>
                    )}

                    {product.process && (
                      <span className="tag tag-process">{product.process}</span>
                    )}

                    {splitCertifications(product.certifications).map((certification) => (
                      <span key={certification} className="tag certification">
                        <Leaf size={12} className="tag-icon" />
                        {certification}
                      </span>
                    ))}
                  </div>

                  {product.moqKg != null && (
                    <div className="product-stat-row">
                      MOQ: <strong>{product.moqKg} kg</strong>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      ) : (
        <div className="product-card product-empty glass-panel animate-fade-in">
          <Package size={48} className="empty-icon" />
          <h3>No products found</h3>
          <p>
            Try a different search, switch sort mode, or relax one of the manual filters.
          </p>
        </div>
      )}
    </div>
  );
}

export default App;
