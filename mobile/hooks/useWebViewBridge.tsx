/*
 * App <-> WebView bridge used by the face engine, the crypto bridge, the signature pad and the PDF viewer:
 * the typed WebView (react-native-webview 14 types its props as "WebViewProps & undefined", which is never in
 * TypeScript 6), sending a message to a page function and the guarded parse of the page messages.
 */
import { useCallback, useEffect, useRef, type ComponentType, type Ref } from 'react';
import {
  WebView as RawWebView,
  type WebViewMessageEvent,
  type WebViewProps,
} from 'react-native-webview';
import { bridgeCall, parseBridgeMessage } from '@/utils/webViewBridge';

export interface WebViewRef {
  injectJavaScript: (script: string) => void;
}

export const WebView = RawWebView as unknown as ComponentType<
  WebViewProps & { ref?: Ref<WebViewRef> }
>;

/**
 * `pageFunction`: global function of the page that receives the app messages (window.__name).
 * `onPageMessage`: called with each message posted by the page (invalid JSON is ignored).
 */
export function useWebViewBridge<Incoming extends object>(
  pageFunction: string,
  onPageMessage: (message: Incoming) => void,
) {
  const ref = useRef<WebViewRef>(null);
  const handler = useRef(onPageMessage);
  useEffect(() => {
    handler.current = onPageMessage;
  }, [onPageMessage]);

  const post = useCallback(
    (message: unknown) => ref.current?.injectJavaScript(bridgeCall(pageFunction, message)),
    [pageFunction],
  );
  /** injects a whole script (e.g. a library) into the page */
  const inject = useCallback(
    (script: string) => ref.current?.injectJavaScript(script + '\n;true;'),
    [],
  );

  const onMessage = useCallback((event: WebViewMessageEvent) => {
    const message = parseBridgeMessage<Incoming>(event.nativeEvent.data);
    if (message) handler.current(message);
  }, []);

  return { ref, post, inject, onMessage };
}
