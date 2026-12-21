package id.viptube.app

import android.app.Application
import id.viptube.app.data.OkHttpDownloader
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class VipTubeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        NewPipe.init(
            OkHttpDownloader(),
            Localization("id", "ID"),
            ContentCountry("ID")
        )
    }
}
