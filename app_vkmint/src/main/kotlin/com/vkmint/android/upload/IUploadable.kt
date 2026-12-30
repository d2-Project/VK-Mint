package com.vkmint.android.upload

import com.vkmint.android.api.PercentagePublisher
import kotlinx.coroutines.flow.Flow

interface IUploadable<T> {
    fun doUpload(
        upload: Upload,
        listener: PercentagePublisher?
    ): Flow<UploadResult<T>>
}