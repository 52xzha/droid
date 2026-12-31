package local.cactus.parts

import android.app.Activity
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.net.NetworkPolicyManager
import android.os.Bundle
import android.widget.*
import android.content.pm.PackageManager
import android.content.pm.ApplicationInfo

class Main : Activity() {
    private val targets = linkedMapOf(
        "com.google.android.googlequicksearchbox" to "Google Поиск и Ассистент",
        "com.google.android.apps.wellbeing" to "Цифровое благополучие",
        "com.google.android.feedback" to "Отзывы Google",
        "com.android.vending" to "Play Маркет"
    )
    private val ops = listOf(AppOpsManager.OP_RUN_IN_BACKGROUND,AppOpsManager.OP_RUN_ANY_IN_BACKGROUND)
    private val appOps by lazy { getSystemService(AppOpsManager::class.java)!! }
    private val net by lazy { getSystemService(NetworkPolicyManager::class.java)!! }
    private val usage by lazy { getSystemService(UsageStatsManager::class.java)!! }
    private val pref by lazy { getSharedPreferences("previous", MODE_PRIVATE) }
    private val deny = NetworkPolicyManager.POLICY_REJECT_METERED_BACKGROUND
    private val allow = NetworkPolicyManager.POLICY_ALLOW_METERED_BACKGROUND
    private fun change(pkg:String, enable:Boolean):Boolean {
        if (!enable && !pref.contains(pkg)) return false
        val info = try { packageManager.getApplicationInfo(pkg,0) }
                   catch(e:PackageManager.NameNotFoundException){return false}
        val uid=info.uid
        if(info.flags and ApplicationInfo.FLAG_SYSTEM==0 || packageManager.getPackagesForUid(uid)?.size!=1) return false
        val bucket = usage.getAppStandbyBucket(pkg)
        val policy = net.getUidPolicy(uid)
        if(enable) {
            if(pref.contains(pkg)) return false
            val edit=pref.edit().putInt(pkg,uid).putInt(pkg+"b",bucket).putInt(pkg+"n",policy)
            for(op in ops) edit.putInt(pkg+op,appOps.unsafeCheckOpRawNoThrow(op,uid,pkg))
            check(edit.commit())
        }
        check(pref.getInt(pkg,-1)==uid)
        val rare=UsageStatsManager.STANDBY_BUCKET_RARE
        val old=pref.getInt(pkg+"b",bucket)
        if(enable && bucket in UsageStatsManager.STANDBY_BUCKET_ACTIVE until rare)
            usage.setAppStandbyBucket(pkg,rare)
        if(!enable && bucket==rare && old in UsageStatsManager.STANDBY_BUCKET_ACTIVE until rare)
            usage.setAppStandbyBucket(pkg,old)
        for(op in ops){
            val prior=pref.getInt(pkg+op,AppOpsManager.MODE_DEFAULT)
            if(prior!=AppOpsManager.MODE_ALLOWED && prior!=AppOpsManager.MODE_DEFAULT)continue
            val current=appOps.unsafeCheckOpRawNoThrow(op,uid,pkg)
            if(enable || current==AppOpsManager.MODE_IGNORED)
                appOps.setMode(op,uid,pkg,if(enable) AppOpsManager.MODE_IGNORED else prior)
        }
        if(pref.getInt(pkg+"n",policy) and (allow or deny)==0) {
            if(enable) net.addUidPolicy(uid,deny)
            else if(policy and deny!=0) net.removeUidPolicy(uid,deny)
        }
        if(!enable) check(pref.edit().remove(pkg).commit())
        return true
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val layout=LinearLayout(this)
        layout.orientation=LinearLayout.VERTICAL
        val pad=(24*resources.displayMetrics.density).toInt()
        layout.setPadding(pad,pad,pad,pad)
        layout.setBackgroundColor(getColor(android.R.color.system_neutral1_900))
        fun label(s:String,size:Float):TextView {
            val t=TextView(this)
            t.text=s
            t.textSize=size
            t.setPadding(0,pad/2,0,pad)
            t.setTextColor(getColor(android.R.color.system_neutral1_100))
            layout.addView(t)
            return t
        }
        label("Экономия ресурсов",28f)
        label("Фоновая работа Google",20f)
        label("Включённый переключатель ограничивает фоновый запуск и трафик в сетях с лимитом. Выключите его, чтобы вернуть предыдущие настройки. Вход в аккаунт и службы доставки уведомлений не ограничиваются.",16f)
        val status=label("Выберите приложения",15f)
        val switches=mutableMapOf<String,Switch>()
        val master=Switch(this)
        master.text="Экономия без ограничения Маркета"
        master.filterTouchesWhenObscured=true
        master.setPadding(0,pad/2,0,pad/2)
        layout.addView(master,-1,-2)
        val market="com.android.vending"
        for((pkg,title) in targets){
            val info=try{packageManager.getApplicationInfo(pkg,0)} catch(e:PackageManager.NameNotFoundException){continue}
            if(info.flags and ApplicationInfo.FLAG_SYSTEM==0 || packageManager.getPackagesForUid(info.uid)?.size!=1)continue
            val v=Switch(this)
            v.text=title
            v.textSize=17f
            v.filterTouchesWhenObscured=true
            v.setPadding(0,pad/2,0,pad/2)
            layout.addView(v,-1,-2)
            switches[pkg]=v
        }
        label("Ограничение Маркета может задержать обновления приложений. Ассистент и статистика использования тоже могут обновляться реже.",15f)
        val group=switches.keys.filter{it!=market}
        fun refresh(busy:Boolean=false){
            master.isEnabled=!busy && group.isNotEmpty()
            master.isChecked=group.isNotEmpty() && group.all{pref.contains(it)}
            for((pkg,v) in switches){
                v.isChecked=pref.contains(pkg)
                v.isEnabled=!busy
            }
        }
        fun applyTo(packages:List<String>,on:Boolean){
            val pending=packages.filter{pref.contains(it)!=on}
            refresh(true)
            status.text="Применяем…"
            Thread {
                val message=try{
                    for(pkg in pending) check(change(pkg,on))
                    "Приложений с ограничениями: "+switches.keys.count{pref.contains(it)}
                } catch(e:Exception) {
                    if(on) pending.forEach {runCatching{change(it,false)}}
                    "Не все настройки применены. Проверьте переключатели. "+e.javaClass.simpleName
                }
                runOnUiThread {refresh();status.text=message}
            }.start()
        }
        refresh()
        master.setOnClickListener{applyTo(group,master.isChecked)}
        for((pkg,v) in switches) v.setOnClickListener{applyTo(listOf(pkg),v.isChecked)}
        setContentView(ScrollView(this).apply {addView(layout)})
    }
}
