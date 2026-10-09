import { Button } from '@/components/Button';
import { SelectField } from '@/components/Field';
import type { JobRole } from '@/types/api';
import { groupByCategory } from '@/utils/groupByCategory';

import styles from './compare.module.css';
import type { CompareSlot } from './useCompareSelection';

interface RoleSelectorsProps {
  roles: JobRole[];
  firstId: number | null;
  secondId: number | null;
  onSelect: (slot: CompareSlot, roleId: number | null) => void;
  onSwap: () => void;
}

interface RoleSelectProps {
  label: string;
  roles: JobRole[];
  value: number | null;
  /** The role chosen on the other side, which cannot be chosen again here. */
  takenId: number | null;
  onChange: (roleId: number | null) => void;
}

function RoleSelect({ label, roles, value, takenId, onChange }: RoleSelectProps) {
  return (
    <SelectField
      label={label}
      value={value ?? ''}
      onChange={(event) => {
        onChange(event.target.value === '' ? null : Number(event.target.value));
      }}
    >
      <option value="">Choose a role</option>
      {groupByCategory(roles).map((group) => (
        <optgroup key={group.category} label={group.label}>
          {group.items.map((role) => (
            <option key={role.id} value={role.id} disabled={role.id === takenId}>
              {role.name}
            </option>
          ))}
        </optgroup>
      ))}
    </SelectField>
  );
}

/** The two role pickers. A role chosen on one side is disabled on the other, so the two always differ. */
export function RoleSelectors({ roles, firstId, secondId, onSelect, onSwap }: RoleSelectorsProps) {
  return (
    <div className={styles.selectors}>
      <RoleSelect
        label="First role"
        roles={roles}
        value={firstId}
        takenId={secondId}
        onChange={(roleId) => {
          onSelect('a', roleId);
        }}
      />
      <div className={styles.versus}>
        <Button variant="ghost" size="sm" onClick={onSwap} disabled={firstId === null && secondId === null}>
          ⇄ Swap
        </Button>
      </div>
      <RoleSelect
        label="Second role"
        roles={roles}
        value={secondId}
        takenId={firstId}
        onChange={(roleId) => {
          onSelect('b', roleId);
        }}
      />
    </div>
  );
}
