import { act, create, type ReactTestRenderer } from 'react-test-renderer';
import { expect, it, vi } from 'vitest';
import { PET_SPECIES, SPECIES_LABELS } from '../src/api/types';
import { PetFormScreen } from '../src/screens/PetFormScreen';

vi.mock('../src/api/client', () => ({
  api: { getPet: async () => ({ name: 'Барсик', species: 'CAT', photoUrl: null }) },
  ApiError: Error,
}));
vi.mock('../src/auth/tokenStore', () => ({ tokenStore: { get: async () => 'token' } }));
vi.mock('../src/navigation/AppStack', () => ({ useNavigation: () => ({ pop: vi.fn() }) }));
vi.mock('../src/components/Typography', () => ({ Text: 'Text', TextInput: 'TextInput' }));
vi.mock('../src/components/DateField', () => ({ DateField: () => null }));
vi.mock('expo-image-picker', () => ({}));

it.each([
  { mode: 'create', petId: undefined, selectedSpecies: [] },
  { mode: 'edit', petId: 42, selectedSpecies: [SPECIES_LABELS.CAT] },
])('renders species with the native radio role in $mode mode', async ({ petId, selectedSpecies }) => {
  let tree: ReactTestRenderer | undefined;

  try {
    await act(async () => { tree = create(<PetFormScreen petId={petId} />); });

    const options = tree!.root.findAllByProps({ accessibilityRole: 'radio' });
    const label = (option: (typeof options)[number]) =>
      option.findByType('Text' as never).props.children;

    expect(options.map(label)).toEqual(PET_SPECIES.map((species) => SPECIES_LABELS[species]));
    expect(options.filter((option) => option.props.accessibilityState.selected).map(label)).toEqual(selectedSpecies);
  } finally {
    await act(async () => tree?.unmount());
  }
});
