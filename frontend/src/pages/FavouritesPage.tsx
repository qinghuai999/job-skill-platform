import { PageHeader } from '@/components/PageHeader';
import { FavouritesList } from '@/features/favourites/FavouritesList';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';

export function FavouritesPage() {
  useDocumentTitle('Favourites');

  return (
    <>
      <PageHeader title="Favourites" description="Jobs you have saved to come back to." />
      <FavouritesList />
    </>
  );
}
