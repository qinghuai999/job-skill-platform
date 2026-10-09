import type { ReactNode } from 'react';

import { AsyncView } from '@/components/AsyncView';
import { Card } from '@/components/Card';
import { EmptyState } from '@/components/EmptyState';
import type { AsyncState } from '@/hooks/useAsync';

interface DashboardWidgetProps<Item> {
  title: string;
  description: string;
  /** This widget's own request. Nothing here knows about the other widgets. */
  state: AsyncState<Item[]>;
  onRetry: () => void;
  emptyMessage: string;
  footer?: ReactNode;
  children: (items: Item[]) => ReactNode;
}

/**
 * The frame shared by the four dashboard widgets: a titled card that shows its own loading,
 * error (with retry), empty or loaded state. Because each widget owns its request and renders
 * through this, one failing endpoint can only ever blank its own card (spec 5 and 40.13).
 */
export function DashboardWidget<Item>({
  title,
  description,
  state,
  onRetry,
  emptyMessage,
  footer,
  children,
}: DashboardWidgetProps<Item>) {
  return (
    <Card title={title} description={description} footer={footer}>
      <AsyncView
        state={state}
        onRetry={onRetry}
        compact
        loadingLabel={`Loading ${title.toLowerCase()}…`}
        errorTitle={`${title} could not be loaded`}
        isEmpty={(items) => items.length === 0}
        empty={<EmptyState compact title="Nothing to show yet" message={emptyMessage} />}
      >
        {children}
      </AsyncView>
    </Card>
  );
}
