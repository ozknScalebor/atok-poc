import type { Messages } from './en';

const tr: Messages = {
  app: { title: 'ATOK Komuta', subtitle: 'Afet saha operasyonları' },
  common: {
    save: 'Kaydet', cancel: 'Vazgeç', delete: 'Sil', close: 'Kapat', refresh: 'Yenile', send: 'Gönder',
    loading: 'Yükleniyor…', none: 'Gösterilecek kayıt yok', yes: 'Evet', no: 'Hayır', search: 'Ara', status: 'Durum',
    name: 'Ad', actions: 'İşlemler', approve: 'Onayla', reject: 'Reddet', online: 'Çevrimiçi', offline: 'Çevrimdışı',
    error: 'Bir hata oluştu: {{message}}', language: 'Dil', logout: 'Çıkış', all: 'Tümü',
  },
  nav: { map: 'Operasyon haritası', messages: 'Mesajlar', tasks: 'Görevler', admin: 'Yönetim', interop: 'AYDES entegrasyonu' },
  login: {
    title: 'Giriş', username: 'Kullanıcı adı', password: 'Parola', submit: 'Devam',
    otpTitle: 'Doğrulama kodu', otpHint: '{{phone}} numarasına gönderilen kodu girin.', otp: 'Kod', verify: 'Doğrula',
    devOtp: 'Geliştirme kodu: {{code}}', demo: 'Demo hesaplar (simülatör): aym.admin, aym.operator / Atok.2026!',
    errors: {
      USER_NOT_IN_AYDES: 'Bu kullanıcı AYDES’te kayıtlı değil.',
      USER_INACTIVE: 'Bu hesap AYDES’te pasif.',
      INVALID_CREDENTIALS: 'Kullanıcı adı veya parola hatalı.',
      ACCOUNT_LOCKED: 'Hesap kilitli. Daha sonra tekrar deneyin.',
      ACCOUNT_DISABLED: 'Bu hesap ATOK’ta devre dışı.',
      OTP_INVALID: 'Kod hatalı.',
      OTP_EXPIRED: 'Kodun süresi doldu. Yeniden giriş yapın.',
      LICENSE_EXPIRED: 'Lisans süreniz doldu. AYM ile iletişime geçin.',
      DEVICE_PENDING_APPROVAL: 'Bu cihaz AYM onayı bekliyor.',
      DEVICE_REVOKED: 'Bu cihaz AYM tarafından iptal edildi.',
      AYDES_UNAVAILABLE: 'AYDES’e ulaşılamıyor. Şu an yeni giriş yapılamaz.',
    },
  },
  map: {
    tools: 'Araçlar', select: 'Seç', point: 'Nokta', line: 'Çizgi', polygon: 'Alan', circle: 'Daire',
    ellipse: 'Elips', arrow: 'Ok', freehand: 'Serbest', text: 'Metin', measureLine: 'Mesafe ölç',
    measureArea: 'Alan ölç', geofence: 'Coğrafi sınır', symbol: 'Sembol', clear: 'Aracı bırak',
    layers: 'Katmanlar', personnel: 'Personel', drawings: 'Çizimler', symbols: 'Semboller', geofences: 'Coğrafi sınırlar',
    tasks: 'Görevler', coordinates: 'Koordinat', units: 'Birim', distance: 'Mesafe', area: 'Alan',
    perimeter: 'Çevre', textPrompt: 'Haritada gösterilecek metin', namePrompt: 'Ad',
    nearest: 'En yakın personel', nearestHint: 'En yakın personeli bulmak için haritaya sağ tıklayın.',
    publishNearest: 'Sonucu AYDES’e de gönder', sendMessage: 'Mesaj', call: 'Ara', history: 'İz geçmişi',
    lastSeen: 'Son görülme', battery: 'Pil', accuracy: 'Doğruluk', team: 'Ekip', institution: 'Kurum',
    speed: 'Hız', stale: 'Önbellek verisi (AYDES erişilemiyor)', online: '{{online}} çevrimiçi / {{known}} bilinen',
    chooseSymbol: 'Bir sembol seçip haritaya tıklayın', exportSld: 'SLD',
  },
  coords: { WGS84_DD: 'WGS84 ondalık', WGS84_DMS: 'WGS84 DMS', UTM: 'UTM', MGRS: 'MGRS', TUREF_TM: 'ITRF96 / TUREF TM (3°)' },
  units: { m: 'metre', km: 'kilometre', mi: 'mil', nmi: 'deniz mili', m2: 'm²', km2: 'km²', ha: 'hektar', donum: 'dönüm' },
  alerts: {
    title: 'Uyarılar', SOS: '{{name}} SOS gönderdi', GEOFENCE: '{{name}}, {{fence}} sınırından {{transition}}',
    ENTER: 'giriş yaptı', EXIT: 'çıktı', dismiss: 'Kapat',
  },
  messages: {
    conversations: 'Konuşmalar', newDirect: 'Yeni birebir mesaj', newGroup: 'Yeni grup', personnelId: 'Personel no',
    groupTitle: 'Grup adı', members: 'Üye numaraları (virgülle)', type: 'Mesaj yazın', pending: 'AYM onayı bekleniyor',
    rejected: 'AYM tarafından reddedildi', SENT: 'Gönderildi', DELIVERED: 'İletildi', READ: 'Okundu', pendingApprovals: 'Onay bekleyen gruplar arası konuşmalar',
  },
  tasks: {
    title: 'Görevler', newTask: 'Yeni görev', type: 'Tür', master: 'Ana sistem', assignee: 'Atanan', description: 'Açıklama',
    incident: 'Olay', create: 'Oluştur', readOnly: 'AYDES yönetir (ATOK’ta salt okunur)',
    status: { NEW: 'Yeni', ASSIGNED: 'Atandı', IN_PROGRESS: 'Sürüyor', DONE: 'Tamamlandı', CANCELLED: 'İptal' },
  },
  admin: {
    users: 'Kullanıcılar ve lisanslar', devices: 'Cihaz onayları', settings: 'Sistem ayarları', license: 'Lisans bitişi',
    extend: 'Uzat', deactivate: 'Sonlandır', activate: 'Etkinleştir', category: 'Kategori', platform: 'Platform', model: 'Model',
    requested: 'İstek zamanı', revoke: 'İptal et', saved: 'Ayarlar kaydedildi',
    fields: {
      locationIntervalSeconds: 'Konum aralığı (sn)', maxDevicesPerUser: 'Kullanıcı başına cihaz', externalLicenseDays: 'Harici lisans (gün)',
      maxFailedLogins: 'En fazla hatalı giriş', lockoutMinutes: 'Kilit süresi (dk)', sessionTimeoutMinutes: 'Oturum süresi (dk)',
      passwordMinLength: 'En kısa parola', otpTtlSeconds: 'Kod geçerliliği (sn)',
    },
  },
  interop: {
    title: 'AYDES entegrasyonu', mode: 'Gönderim modu', DRY_RUN: 'Yalnız hazırla (gönderme)', SEND: 'AYDES’e gönder',
    releaseHeld: 'Gönderime geçince bekleyen ürünleri de gönder', circuits: 'Servis devreleri', cache: 'Referans önbelleği',
    outbox: 'Giden kutusu', product: 'Ürün', incident: 'Olay', version: 'Sürüm', lifecycle: 'Yaşam döngüsü', attempts: 'Deneme',
    errors: 'Hatalar', sync: 'Şimdi eşitle', summary: 'Operasyon özeti yayımla', chaos: 'Simülatör hata enjeksiyonu',
    outage: 'Kesinti', latency: 'Gecikme (ms)', errorRate: 'Hata oranı', reset: 'Hataları sıfırla', envelope: 'Zarf',
    lastSync: 'Son eşitleme',
  },
};

export default tr;
