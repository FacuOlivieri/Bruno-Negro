import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { getCategories, getProducts } from '../api/products';

// Productos y categorías se leen una vez y los comparten todas las pantallas.
const CatalogContext = createContext(null);

export function CatalogProvider({ children }) {
  const [state, setState] = useState({ status: 'loading', products: [], categories: [] });

  const reload = useCallback(async () => {
    setState((s) => ({ ...s, status: 'loading' }));
    try {
      const [products, categories] = await Promise.all([getProducts(), getCategories()]);
      setState({ status: 'ready', products, categories });
    } catch {
      setState({ status: 'error', products: [], categories: [] });
    }
  }, []);

  useEffect(() => { reload(); }, [reload]);

  return <CatalogContext value={{ ...state, reload }}>{children}</CatalogContext>;
}

export const useCatalog = () => useContext(CatalogContext);
