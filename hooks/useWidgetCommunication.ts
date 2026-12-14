import { useEffect } from 'react';
import DefaultPreference from 'react-native-default-preference';
import { GROUP_IO_BLUEWALLET } from '../blue_modules/currency';
import SettingsModule from '../blue_modules/SettingsModule';
import { useSettings } from './context/useSettings';
import { useStorage } from './context/useStorage';
import useWidgetCommunicationShared, { isBalanceDisplayAllowed, setBalanceDisplayAllowed } from './useWidgetCommunication.ios';

// Android: reuses the shared widget data (balance + latest transaction time) and additionally
// stores the first visible wallet's label and receive address for the home-screen wallet widget.
const WALLET_LABEL_KEY = 'WidgetCommunicationWalletLabel';
const RECEIVE_ADDRESS_KEY = 'WidgetCommunicationReceiveAddress';

const getReceiveAddress = (wallet: any): string => {
  try {
    if (typeof wallet._getExternalAddressByIndex === 'function' && typeof wallet.getNextFreeAddressIndex === 'function') {
      return wallet._getExternalAddressByIndex(wallet.getNextFreeAddressIndex()) || '';
    }
    if (typeof wallet.getAddress === 'function') {
      return wallet.getAddress() || '';
    }
  } catch (_) {}
  return '';
};

const useWidgetCommunication = (): void => {
  useWidgetCommunicationShared();
  const { wallets, walletsInitialized } = useStorage();
  const { isWidgetBalanceDisplayAllowed } = useSettings();

  useEffect(() => {
    if (!walletsInitialized) return;
    const timer = setTimeout(async () => {
      try {
        const wallet = isWidgetBalanceDisplayAllowed ? wallets.find(w => !w.hideBalance) : undefined;
        const label = wallet ? String(wallet.getLabel()) : '';
        const address = wallet ? getReceiveAddress(wallet) : '';
        await DefaultPreference.setName(GROUP_IO_BLUEWALLET);
        await Promise.all([DefaultPreference.set(WALLET_LABEL_KEY, label), DefaultPreference.set(RECEIVE_ADDRESS_KEY, address)]);
        // Balance is written by the shared hook (debounced 500 ms); refresh widgets after it.
        await SettingsModule?.reloadWalletWidgets?.();
      } catch (error) {
        console.error('Failed to update Android wallet widget:', error);
      }
    }, 1500);
    return () => clearTimeout(timer);
  }, [wallets, walletsInitialized, isWidgetBalanceDisplayAllowed]);
};

export { isBalanceDisplayAllowed, setBalanceDisplayAllowed };
export default useWidgetCommunication;
