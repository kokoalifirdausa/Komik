import { komikindoProvider } from './komikindo.js';
import { shinigamiProvider } from './shinigami.js';
import type { SourceId } from './types.js';
import type { Provider } from './provider.js';

export const providers: Record<SourceId, Provider> = {
  shinigami: shinigamiProvider,
  komikindo: komikindoProvider,
};

export const providerList: Provider[] = [shinigamiProvider, komikindoProvider];

export function isSourceId(value: string): value is SourceId {
  return value in providers;
}

export function getProvider(source: string): Provider | undefined {
  return isSourceId(source) ? providers[source] : undefined;
}

export type { Provider } from './provider.js';
