package com.euthopiar.download

/** Compatibility component for notifications/PendingIntents created by pre-Cinemo builds. */
@Deprecated("Use com.cinemo.download.CinemoDownloadService")
class EuthopiarDownloadService : com.cinemo.download.CinemoDownloadService()
