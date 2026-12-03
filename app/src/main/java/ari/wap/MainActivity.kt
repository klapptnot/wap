package ari.wap

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class MainActivity :
  ComponentActivity(),
  XposedServiceHelper.OnServiceListener {
  private lateinit var controller: WapController

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    controller = WapController(this)
    controller.attach()
    XposedServiceHelper.registerListener(this)
    setContent { WapApp(controller) }
  }

  override fun onServiceBind(service: XposedService) {
    MainActivity.shared = service
    runOnUiThread { controller.onServiceBind(service) }
  }

  override fun onServiceDied(service: XposedService) {
    MainActivity.shared = null
    runOnUiThread { controller.onServiceDied(service) }
  }

  override fun onDestroy() {
    controller.detach()
    super.onDestroy()
  }

  companion object {
    @JvmField
    @Volatile
    var shared: XposedService? = null
  }
}
