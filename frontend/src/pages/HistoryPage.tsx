import { PageHeader } from '@/components/PageHeader';
import { HistoryList } from '@/features/history/HistoryList';
import { useDocumentTitle } from '@/hooks/useDocumentTitle';

export function HistoryPage() {
  useDocumentTitle('History');

  return (
    <>
      <PageHeader title="History" description="Jobs you have viewed, most recent first." />
      <HistoryList />
    </>
  );
}
