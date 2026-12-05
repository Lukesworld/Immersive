package com.immersive.app
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.immersive.app.service.ImmersiveAccessibilityService

class PulseService:NotificationListenerService(){ override fun onNotificationPosted(sbn:StatusBarNotification?){ if(sbn!=null && sbn.packageName!=packageName && !sbn.isOngoing && Prefs(this).bool("notification_pulse")) ImmersiveAccessibilityService.current?.notificationPulse() } }
class PauseTile:TileService(){override fun onStartListening(){super.onStartListening();update()};override fun onClick(){super.onClick();val p=Prefs(this);if(p.bool("consent"))p.set("enabled",!p.bool("enabled"));update()};private fun update(){qsTile?.apply{state=if(Prefs(this@PauseTile).active)Tile.STATE_ACTIVE else Tile.STATE_INACTIVE;updateTile()}}}
