package com.euthopiar.download

import android.os.Build
import androidx.annotation.RequiresApi

/** Compatibility component for persisted JobScheduler entries created by pre-Cinemo builds. */
@Deprecated("Use com.cinemo.download.CinemoDownloadJobService")
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class EuthopiarDownloadJobService : com.cinemo.download.CinemoDownloadJobService()
