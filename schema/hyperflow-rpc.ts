import { RpcTarget } from "capnweb";

/**
 * Hyperflow RPC Spec
 * Consolidating communication for Chrome Ext, VSCode Ext, Hub, and Mobile.
 *
 * Based on Cloudflare Cap'n Web (capnweb) model.
 */

/**
 * The central Hub (Shadow Client).
 * Usually implemented by the Rust or Kotlin backend.
 */
export interface Hub extends RpcTarget {
  /**
   * Connect to the hub, providing a controller that allows the Hub
   * to call back into the client (e.g. to drive the browser).
   */
  connect(info: ClientInfo, controller: ClientController): Promise<HubSession>;

  /**
   * Lightweight logging for all services.
   */
  pushLog(entry: LogEntry): Promise<void>;
}

/**
 * An active session with the Hub, providing access to specialized services.
 */
export interface HubSession extends RpcTarget {
  /** Access Git operations and repository state. */
  getGit(): Promise<GitManager>;

  /** Access/Watch the filesystem. */
  getFileSystem(): Promise<FileSystem>;

  /** Access OS-level automation (Keyboard/Mouse/Hotkeys). */
  getAutomation(): Promise<AutomationManager>;

  /** Stream audio for the "Walkie Talkie" mode (STT). */
  streamVoice(): Promise<VoiceStreamer>;

  /** Subscribe to global Hyperflow events. */
  subscribe(observer: EventObserver): Promise<void>;

  /** Close the session. */
  disconnect(): Promise<void>;
}

/**
 * Capabilities provided by the client (Extension/Mobile) to the Hub.
 * This is the "stub" passed during connection.
 */
export interface ClientController extends RpcTarget {
  /** Hub calls this to execute a command on the client. */
  execute(command: ClientCommand): Promise<CommandResult>;

  /** Get current context (active file, selection, DOM info). */
  getContext(): Promise<ClientContext>;
}

// --- Supporting Interfaces & Types ---

export interface ClientInfo {
  id: string;
  type: "browser" | "vscode" | "mobile" | "agent";
  version: string;
}

export interface LogEntry {
  level: "info" | "warn" | "error" | "debug";
  source: string;
  message: string;
  timestamp: number;
}

export type ClientCommand =
  | { type: "openFile"; path: string; line?: number; col?: number }
  | { type: "insertText"; text: string }
  | { type: "scroll"; direction: "up" | "down"; amount: number }
  | { type: "click"; selector: string }
  | { type: "notify"; title: string; message: string };

export interface CommandResult {
  success: boolean;
  error?: string;
  data?: any;
}

export interface ClientContext {
  activeFile?: string;
  selection?: { start: number; end: number };
  focusedElement?: string;
}

export interface VoiceStreamer extends RpcTarget {
  pushChunk(data: Uint8Array): Promise<void>;
  stop(): Promise<string>; // Returns final transcription
}

export interface EventObserver extends RpcTarget {
  onEvent(event: HyperflowEvent): void;
}

export type HyperflowEvent =
  | { type: "agentOutput"; text: string }
  | {
      type: "fileChange";
      path: string;
      changeType: "created" | "modified" | "deleted";
    }
  | { type: "statusUpdate"; component: string; status: string };

// Placeholders for complex subsystems
export interface GitManager extends RpcTarget {
  getCurrentBranch(): Promise<string>;
  getDiff(): Promise<string>;
}

export interface FileSystem extends RpcTarget {
  readFile(path: string): Promise<string>;
  writeFile(path: string, content: string): Promise<void>;
}

export interface AutomationManager extends RpcTarget {
  typeText(text: string): Promise<void>;
  pressKey(key: string, modifiers?: string[]): Promise<void>;
  moveMouse(x: number, y: number): Promise<void>;
  clickMouse(button: "left" | "right" | "middle"): Promise<void>;
}
