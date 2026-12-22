const en = {
  app: { title: 'ATOK Command', subtitle: 'Disaster field operations' },
  common: {
    save: 'Save', cancel: 'Cancel', delete: 'Delete', close: 'Close', refresh: 'Refresh', send: 'Send',
    loading: 'Loading…', none: 'Nothing to show', yes: 'Yes', no: 'No', search: 'Search', status: 'Status',
    name: 'Name', actions: 'Actions', approve: 'Approve', reject: 'Reject', online: 'Online', offline: 'Offline',
    error: 'Something went wrong: {{message}}', language: 'Language', logout: 'Sign out', all: 'All',
  },
  nav: { map: 'Operations map', messages: 'Messages', tasks: 'Tasks', admin: 'Administration', interop: 'AYDES integration' },
  login: {
    title: 'Sign in', username: 'Username', password: 'Password', submit: 'Continue',
    otpTitle: 'Verification code', otpHint: 'Enter the code sent to {{phone}}.', otp: 'Code', verify: 'Verify',
    devOtp: 'Development code: {{code}}', demo: 'Demo accounts (simulator): aym.admin, aym.operator / Atok.2026!',
    errors: {
      USER_NOT_IN_AYDES: 'This user is not registered in AYDES.',
      USER_INACTIVE: 'This account is inactive in AYDES.',
      INVALID_CREDENTIALS: 'Username or password is wrong.',
      ACCOUNT_LOCKED: 'Account is locked. Try again later.',
      ACCOUNT_DISABLED: 'This account is disabled in ATOK.',
      OTP_INVALID: 'The code is wrong.',
      OTP_EXPIRED: 'The code has expired. Sign in again.',
      LICENSE_EXPIRED: 'Your license has expired. Contact AYM.',
      DEVICE_PENDING_APPROVAL: 'This device waits for AYM approval.',
      DEVICE_REVOKED: 'This device was revoked by AYM.',
      AYDES_UNAVAILABLE: 'AYDES cannot be reached. New sign-ins are not possible right now.',
    },
  },
  map: {
    tools: 'Tools', select: 'Select', point: 'Point', line: 'Line', polygon: 'Polygon', circle: 'Circle',
    ellipse: 'Ellipse', arrow: 'Arrow', freehand: 'Freehand', text: 'Text', measureLine: 'Measure distance',
    measureArea: 'Measure area', geofence: 'Geofence', symbol: 'Symbol', clear: 'Stop tool',
    layers: 'Layers', personnel: 'Personnel', drawings: 'Drawings', symbols: 'Symbols', geofences: 'Geofences',
    tasks: 'Tasks', coordinates: 'Coordinates', units: 'Units', distance: 'Distance', area: 'Area',
    perimeter: 'Perimeter', textPrompt: 'Text to show on the map', namePrompt: 'Name',
    nearest: 'Nearest personnel', nearestHint: 'Right-click the map to find the nearest personnel.',
    publishNearest: 'Also send the result to AYDES', sendMessage: 'Message', call: 'Call', history: 'Track history',
    lastSeen: 'Last seen', battery: 'Battery', accuracy: 'Accuracy', team: 'Team', institution: 'Institution',
    speed: 'Speed', stale: 'Cached data (AYDES unreachable)', online: '{{online}} online / {{known}} known',
    chooseSymbol: 'Choose a symbol, then click the map', exportSld: 'SLD',
  },
  coords: { WGS84_DD: 'WGS84 decimal', WGS84_DMS: 'WGS84 DMS', UTM: 'UTM', MGRS: 'MGRS', TUREF_TM: 'ITRF96 / TUREF TM (3°)' },
  units: { m: 'metres', km: 'kilometres', mi: 'miles', nmi: 'nautical miles', m2: 'm²', km2: 'km²', ha: 'hectares', donum: 'dönüm' },
  alerts: {
    title: 'Alerts', SOS: 'SOS from {{name}}', GEOFENCE: '{{name}} {{transition}} {{fence}}',
    ENTER: 'entered', EXIT: 'left', dismiss: 'Dismiss',
  },
  messages: {
    conversations: 'Conversations', newDirect: 'New direct message', newGroup: 'New group', personnelId: 'Personnel id',
    groupTitle: 'Group title', members: 'Member ids (comma separated)', type: 'Type a message', pending: 'Waiting for AYM approval',
    rejected: 'Rejected by AYM', SENT: 'Sent', DELIVERED: 'Delivered', READ: 'Read', pendingApprovals: 'Cross-group conversations waiting for approval',
  },
  tasks: {
    title: 'Tasks', newTask: 'New task', type: 'Type', master: 'Master system', assignee: 'Assignee', description: 'Description',
    incident: 'Incident', create: 'Create', readOnly: 'Mastered by AYDES (read only in ATOK)',
    status: { NEW: 'New', ASSIGNED: 'Assigned', IN_PROGRESS: 'In progress', DONE: 'Done', CANCELLED: 'Cancelled' },
  },
  admin: {
    users: 'Users and licenses', devices: 'Device approvals', settings: 'System settings', license: 'License until',
    extend: 'Extend', deactivate: 'End', activate: 'Activate', category: 'Category', platform: 'Platform', model: 'Model',
    requested: 'Requested', revoke: 'Revoke', saved: 'Settings saved',
    fields: {
      locationIntervalSeconds: 'Location interval (s)', maxDevicesPerUser: 'Devices per user', externalLicenseDays: 'External license (days)',
      maxFailedLogins: 'Max failed sign-ins', lockoutMinutes: 'Lockout (min)', sessionTimeoutMinutes: 'Session timeout (min)',
      passwordMinLength: 'Minimum password length', otpTtlSeconds: 'Code validity (s)',
    },
  },
  interop: {
    title: 'AYDES integration', mode: 'Outbound mode', DRY_RUN: 'Prepare only (do not send)', SEND: 'Send to AYDES',
    releaseHeld: 'Release held products when switching to send', circuits: 'Service circuits', cache: 'Reference cache',
    outbox: 'Outbox', product: 'Product', incident: 'Incident', version: 'Version', lifecycle: 'Lifecycle', attempts: 'Attempts',
    errors: 'Errors', sync: 'Sync now', summary: 'Publish operation summary', chaos: 'Simulator fault injection',
    outage: 'Outage', latency: 'Latency (ms)', errorRate: 'Error rate', reset: 'Reset faults', envelope: 'Envelope',
    lastSync: 'Last sync',
  },
};

export default en;
type Widen<T> = { [K in keyof T]: T[K] extends string ? string : Widen<T[K]> };
export type Messages = Widen<typeof en>;
