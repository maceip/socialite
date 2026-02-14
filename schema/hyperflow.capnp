@0xde5a7b8c1d2e3f4a;

# Hyperflow Spinal Cord RPC Schema
# Formalized using Cap'n Proto. Used by capnweb (JS), capnp-rust, and capnp-kotlin.

interface Hub {
  # The central "Shadow Client" / Hybrid Host.

  connect @0 (clientInfo :ClientInfo, controller :Controller) -> (session :Session);
  # Handshake: Client provides its info and a 'Controller' stub back to the Hub.
  # This enables bidirectional capability.

  reportLog @1 (entry :LogEntry) -> ();
  # Passive telemetry.
}

interface Session {
  # Active session with the Hub.

  getGit @0 () -> (GitManager);
  getFs @1 () -> (FileSystem);
  getAutomation @4 () -> (AutomationManager);
  
  streamVoice @2 () -> (VoiceStreamer);
  # For the Walkie-Talkie companion app.

  subscribe @3 (observer :EventObserver) -> ();
  # Real-time event bus subscription.
}

interface Controller {
  # Capabilities provided by the client (Extension/Mobile) to the Hub.

  execute @0 (cmd :Command) -> (result :CommandResult);
  # The Hub telling the extension to do something (click, type, open).

  ping @1 () -> ();
}

interface VoiceStreamer {
  pushAudio @0 (chunk :Data) -> ();
  stop @1 () -> (transcription :Text);
}

interface EventObserver {
  onEvent @0 (event :Event) -> ();
}

# --- Data Structures ---

struct ClientInfo {
  id @0 :Text;
  type @1 :ClientType;
  metadata @2 :List(Property);
}

enum ClientType {
  browser @0;
  vscode @1;
  mobile @2;
  agent @3; # External agent like Antigravity
}

struct LogEntry {
  timestamp @0 :Float64;
  source @1 :Text;
  level @2 :LogLevel;
  message @3 :Text;
}

enum LogLevel { info @0; warn @1; error @2; debug @3; }

struct Command {
  union {
    openFile @0 :FileRequest;
    insertText @1 :Text;
    runAction @2 :Text;
    navigate @3 :Text;
  }
}

struct FileRequest {
  path @0 :Text;
  line @1 :Int32;
  col @2 :Int32;
}

struct CommandResult {
  success @0 :Bool;
  error @1 :Text;
}

struct Event {
  union {
    agentMessage @0 :Text;
    systemStatus @1 :Text;
    fileChanged @2 :Text;
  }
}

struct Property {
  key @0 :Text;
  value @1 :Text;
}

interface GitManager {} # Placeholder
interface FileSystem {} # Placeholder

interface AutomationManager {
  typeText @0 (text :Text) -> ();
  pressKey @1 (key :Text, modifiers :List(Text)) -> ();
  moveMouse @2 (x :Int32, y :Int32) -> ();
  clickMouse @3 (button :MouseButton) -> ();
}

enum MouseButton { left @0; right @1; middle @2; }
