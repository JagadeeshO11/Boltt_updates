package com.jagadeesh.bolttisland

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("boltt_shift", Context.MODE_PRIVATE) }
    private var tab = "CALENDAR"
    private var visibleMonth = YearMonth.now()
    private var selectedDate = LocalDate.now()
    private var multiSelectMode = false
    private val selectedDates = linkedSetOf<LocalDate>()
    private val bg = Color.rgb(10,15,29)
    private val panel = Color.rgb(22,30,49)
    private val muted = Color.rgb(157,173,197)
    private val accent = Color.rgb(119,107,255)
    private val mint = Color.rgb(67,214,170)
    private val gold = Color.rgb(246,190,91)
    private lateinit var content: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor=bg; window.navigationBarColor=bg
        WindowCompat.setDecorFitsSystemWindows(window,false)
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),44)
        AlarmScheduler.rescheduleAll(this); render()
    }
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun shape(c:Int,r:Int=18)=GradientDrawable().apply{setColor(c);cornerRadius=dp(r).toFloat()}
    private fun t(s:String,z:Float=14f,c:Int=Color.WHITE,b:Boolean=false)=TextView(this).apply{text=s;textSize=z;setTextColor(c);if(b)setTypeface(typeface,Typeface.BOLD)}
    private fun v()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun h()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun gap(n:Int)=View(this).apply{layoutParams=LinearLayout.LayoutParams(1,dp(n))}
    private fun card()=v().apply{setPadding(dp(15),dp(14),dp(15),dp(14));background=shape(panel,20)}
    private fun btn(s:String,p:Boolean=false)=t(s,13f,Color.WHITE,true).apply{gravity=Gravity.CENTER;setPadding(dp(10),dp(11),dp(10),dp(11));background=shape(if(p)accent else Color.rgb(42,52,75),14);isClickable=true;isFocusable=true}
    private val months=arrayOf("జనవరి","ఫిబ్రవరి","మార్చి","ఏప్రిల్","మే","జూన్","జూలై","ఆగస్టు","సెప్టెంబర్","అక్టోబర్","నవంబర్","డిసెంబర్")
    private fun shiftType()=prefs.getString("shift_type","B")?.let { when(it) { "DAY"->"B"; "NIGHT"->"C"; else->it } }?:"B"
    private fun shiftStart(type:String=shiftType()):String {
        val key=if(type=="C")"c_start" else "b_start"
        val fallback=if(type=="C")"19:00" else "07:00"
        return prefs.getString(key,if(type=="C")fallback else prefs.getString("shift_start",fallback))?:fallback
    }
    private fun shiftEnd(type:String=shiftType()):String {
        val key=if(type=="C")"c_end" else "b_end"
        val fallback=if(type=="C")"07:00" else "19:00"
        return prefs.getString(key,if(type=="C")fallback else prefs.getString("shift_end",fallback))?:fallback
    }
    private fun eventData()=try{JSONArray(prefs.getString("calendar_events","[]"))}catch(_:Exception){JSONArray()}
    private fun saveEvents(a:JSONArray){prefs.edit().putString("calendar_events",a.toString()).apply()}
    private fun events(date:LocalDate):List<JSONObject>{val a=eventData();return(0 until a.length()).mapNotNull{a.optJSONObject(it)}.filter{it.optString("date")==date.toString()}}
    private fun render(){
        val root=v().apply{setBackgroundColor(bg)}
        val head=v().apply{setPadding(dp(19),dp(17),dp(19),dp(10))}
        val brand=h();brand.addView(t("BOLTT",21f,Color.WHITE,true));brand.addView(t(" SHIFT",21f,mint,true));brand.addView(View(this),LinearLayout.LayoutParams(0,1,1f));brand.addView(t("SHIFT • LIFE • TIME",10f,muted,true))
        head.addView(brand);head.addView(t("Your personal shift calendar",12f,muted));root.addView(head)
        val scroll=ScrollView(this).apply{clipToPadding=false;isVerticalScrollBarEnabled=false;isHorizontalScrollBarEnabled=false;overScrollMode=View.OVER_SCROLL_NEVER;setPadding(dp(16),dp(8),dp(16),dp(16))}
        content=v();scroll.addView(content);root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav=h().apply{setPadding(dp(6),dp(7),dp(6),dp(8));setBackgroundColor(Color.rgb(14,21,37))}
        listOf("CALENDAR" to "Calendar","ALARMS" to "Alarms","SHIFT" to "Shift","PAY" to "Pay","ROUTINE" to "Tasks").forEach{(key,label)->
            nav.addView(t(label,11f,if(tab==key)Color.WHITE else muted,tab==key).apply{gravity=Gravity.CENTER;setPadding(0,dp(12),0,dp(12));if(tab==key)background=shape(Color.rgb(55,53,105),13);setOnClickListener{tab=key;render()}},LinearLayout.LayoutParams(0,dp(46),1f))
        }
        root.addView(nav);setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(root)
        when(tab){"CALENDAR"->calendarPage();"ALARMS"->alarmsPage();"SHIFT"->shiftPage();"PAY"->payPage();else->routinePage()}
    }

    private fun calendarPage(){
        val today=LocalDate.now()
        val top=h();top.addView(t("MONTH VIEW",11f,Color.rgb(174,164,255),true));top.addView(View(this),LinearLayout.LayoutParams(0,1,1f))
        top.addView(btn("TODAY").apply{setOnClickListener{selectedDate=today;visibleMonth=YearMonth.from(today);render()}})
        content.addView(top);content.addView(gap(9))
        val shortcuts=card();val shortcutRow=h()
        shortcutRow.addView(btn("🍱 Meals",true).apply{setOnClickListener{addMealSet()}},LinearLayout.LayoutParams(0,dp(42),1f))
        shortcutRow.addView(View(this),LinearLayout.LayoutParams(dp(6),1))
        shortcutRow.addView(btn("💧 Water").apply{setOnClickListener{waterReminderDialog()}},LinearLayout.LayoutParams(0,dp(42),1f))
        shortcutRow.addView(View(this),LinearLayout.LayoutParams(dp(6),1))
        shortcutRow.addView(btn("↻ Roster").apply{setOnClickListener{quickRoster()}},LinearLayout.LayoutParams(0,dp(42),1f))
        shortcuts.addView(shortcutRow);content.addView(shortcuts);content.addView(gap(9))
        if(multiSelectMode){
            val bulk=card()
            bulk.addView(t("${selectedDates.size} dates selected",15f,mint,true));bulk.addView(gap(7))
            val br=h()
            br.addView(btn("Assign shift",true).apply{setOnClickListener{assignSelectedDates()}},LinearLayout.LayoutParams(0,dp(43),1f))
            br.addView(View(this),LinearLayout.LayoutParams(dp(7),1))
            br.addView(btn("Clear").apply{setOnClickListener{selectedDates.clear();multiSelectMode=false;render()}},LinearLayout.LayoutParams(0,dp(43),1f))
            bulk.addView(br);content.addView(bulk);content.addView(gap(9))
        } else {
            content.addView(t("Tip: long-press a date, then tap other dates to select multiple days.",11f,muted))
            content.addView(gap(6))
        }
        val cal=card();val mh=h()
        mh.addView(btn("‹").apply{setOnClickListener{visibleMonth=visibleMonth.minusMonths(1);selectedDate=visibleMonth.atDay(1);render()}},LinearLayout.LayoutParams(dp(44),dp(42)))
        val title=v().apply{gravity=Gravity.CENTER}
        title.addView(t(visibleMonth.month.getDisplayName(TextStyle.FULL,Locale.ENGLISH).uppercase(),16f,Color.WHITE,true).apply{gravity=Gravity.CENTER})
        title.addView(t(months[visibleMonth.monthValue-1]+"  "+visibleMonth.year,12f,muted).apply{gravity=Gravity.CENTER})
        mh.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        mh.addView(btn("›").apply{setOnClickListener{visibleMonth=visibleMonth.plusMonths(1);selectedDate=visibleMonth.atDay(1);render()}},LinearLayout.LayoutParams(dp(44),dp(42)))
        cal.addView(mh);cal.addView(gap(10))
        val weekdays=h();listOf("ఆది","సోమ","మంగళ","బుధ","గురు","శుక్ర","శని").forEachIndexed{i,s->weekdays.addView(t(s,10f,if(i==0||i==6)gold else muted,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,dp(28),1f))}
        cal.addView(weekdays)
        val offset=visibleMonth.atDay(1).dayOfWeek.value%7
        val cells=((offset+visibleMonth.lengthOfMonth()+6)/7)*7
        var cell=0
        while(cell<cells){
            val row=h()
            for(col in 0..6){
                val day=cell-offset+1
                if(day in 1..visibleMonth.lengthOfMonth()){
                    val date=visibleMonth.atDay(day);val chosen=date==selectedDate;val isToday=date==today;val has=events(date).isNotEmpty()
                    val multiChosen=date in selectedDates
                    val box=v().apply{gravity=Gravity.CENTER;setPadding(0,dp(5),0,dp(3));if(multiChosen)background=shape(mint,12) else if(chosen)background=shape(accent,12) else if(isToday)background=shape(Color.rgb(39,55,74),12)
                        setOnClickListener{if(multiSelectMode){if(!selectedDates.add(date))selectedDates.remove(date)}else{selectedDate=date};render()}
                        setOnLongClickListener{multiSelectMode=true;selectedDates.add(date);selectedDate=date;render();true}}
                    box.addView(t(day.toString(),14f,if(multiChosen)bg else if(chosen)Color.WHITE else if(isToday)mint else Color.rgb(232,237,247),chosen||isToday||multiChosen).apply{gravity=Gravity.CENTER})
                    box.addView(t(if(has)"•" else " ",10f,gold,true).apply{gravity=Gravity.CENTER})
                    row.addView(box,LinearLayout.LayoutParams(0,dp(48),1f))
                }else row.addView(View(this),LinearLayout.LayoutParams(0,dp(48),1f))
                cell++
            }
            cal.addView(row)
        }
        cal.addView(gap(8));cal.addView(t("● Today     • Event saved",10f,muted));content.addView(cal);content.addView(gap(12))

        val day=card()
        day.addView(t(selectedDate.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")),18f,Color.WHITE,true))
        day.addView(t(selectedDate.dayOfMonth.toString()+" "+months[selectedDate.monthValue-1]+" "+selectedDate.year,12f,muted));day.addView(gap(9))
        val shift=if(selectedDate==today)shiftType() else prefs.getString("shift_"+selectedDate,"NOT_SET")?:"NOT_SET"
        val shiftText=when(shift){"B","DAY"->"☀ B SHIFT  "+shiftStart("B")+"–"+shiftEnd("B");"C","NIGHT"->"☾ C SHIFT  "+shiftStart("C")+"–"+shiftEnd("C");"OFF"->"✦ WEEK OFF";else->"SHIFT NOT PLANNED"}
        day.addView(t(shiftText,13f,mint,true));day.addView(gap(10))
        val actions=h()
        actions.addView(btn("＋ Add event",true).apply{setOnClickListener{addEvent()}},LinearLayout.LayoutParams(0,dp(43),1f))
        actions.addView(View(this),LinearLayout.LayoutParams(dp(7),1))
        actions.addView(btn("Set shift").apply{setOnClickListener{setDateShift()}},LinearLayout.LayoutParams(0,dp(43),1f))
        day.addView(actions);content.addView(day);content.addView(gap(11))

        val agenda=card();agenda.addView(t("DAY AGENDA",11f,Color.rgb(174,164,255),true));agenda.addView(gap(7))
        val list=events(selectedDate)
        if(list.isEmpty())agenda.addView(t("No events yet. Add a work task, appointment, payment or personal event.",13f,muted))
        list.forEach{e->val r=h();r.addView(t(e.optString("time","All day"),13f,mint,true),LinearLayout.LayoutParams(dp(75),-2));r.addView(t(e.optString("title"),14f,Color.WHITE,true),LinearLayout.LayoutParams(0,-2,1f));r.addView(t("×",20f,muted).apply{setOnClickListener{removeEvent(e.optLong("id"));render()}});agenda.addView(r);agenda.addView(gap(6))}
        content.addView(agenda);content.addView(gap(11))

        teluguPanchangam()
        content.addView(gap(11))
        val quick=card();quick.addView(t("QUICK ACTIONS",11f,Color.rgb(174,164,255),true));quick.addView(gap(8))
        val q=h()
        q.addView(btn("⏰ Alarms").apply{setOnClickListener{tab="ALARMS";render()}},LinearLayout.LayoutParams(0,dp(43),1f))
        q.addView(View(this),LinearLayout.LayoutParams(dp(6),1))
        q.addView(btn("🍱 Meals").apply{setOnClickListener{addMealSet()}},LinearLayout.LayoutParams(0,dp(43),1f))
        q.addView(View(this),LinearLayout.LayoutParams(dp(6),1))
        q.addView(btn("✓ Tasks").apply{setOnClickListener{tab="ROUTINE";render()}},LinearLayout.LayoutParams(0,dp(43),1f))
        quick.addView(q);content.addView(quick)
    }

    private fun teluguPanchangam(){
        val c=card();c.addView(t("తెలుగు పంచాంగం  •  TELUGU PANCHANGAM",12f,gold,true));c.addView(gap(7))
        if(selectedDate==LocalDate.of(2026,11,23)){
            c.addView(t("శ్రీ పరాభవ నామ సంవత్సరం  •  కార్తీక మాసం",14f,Color.WHITE,true))
            c.addView(t("శుక్ల పక్షం  •  సోమవారం",12f,muted));c.addView(gap(8))
            pLine(c,"తిథి","శుక్ల చతుర్దశి • రా. 11:42 వరకు")
            pLine(c,"నక్షత్రం","భరణి • 24 Nov ఉ. 2:02 వరకు")
            pLine(c,"యోగం","వరీయాన్ • రా. 7:58 వరకు")
            pLine(c,"సూర్యోదయం / అస్తమయం","ఉ. 6:14 / సా. 5:40")
            pLine(c,"రాహుకాలం","ఉ. 7:40 – 9:06")
            c.addView(t("Srikalahasti reference timings • IST",10f,muted))
        }else{
            c.addView(t("ఎంచుకున్న తేదీకి తిథి, నక్షత్రం, యోగం, కరణం మరియు శుభ సమయాలు చూడండి.",13f,Color.WHITE))
            c.addView(t("Selected date: "+selectedDate,11f,muted))
        }
        c.addView(gap(9))
        c.addView(btn("పూర్తి పంచాంగం చూడండి  ↗",true).apply{setOnClickListener{
            val url="https://vaya.so/tools/panchang?d="+selectedDate+"&l=srikalahasti"
            startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))
        }})
        content.addView(c)
    }
    private fun pLine(parent:LinearLayout,a:String,b:String){val r=h();r.addView(t(a,11f,muted),LinearLayout.LayoutParams(dp(125),-2));r.addView(t(b,11f,Color.WHITE,true),LinearLayout.LayoutParams(0,-2,1f));parent.addView(r);parent.addView(gap(5))}
    private fun addEvent(){
        val name=EditText(this).apply{hint="Event name";setTextColor(Color.WHITE);setHintTextColor(muted)}
        val time=EditText(this).apply{hint="Time (HH:mm) or leave blank";setTextColor(Color.WHITE);setHintTextColor(muted)}
        val box=v().apply{setPadding(dp(18),0,dp(18),0);addView(name);addView(time)}
        android.app.AlertDialog.Builder(this).setTitle("Add event • "+selectedDate).setView(box).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
            val title=name.text.toString().trim();if(title.isNotEmpty()){val a=eventData();a.put(JSONObject().put("id",System.currentTimeMillis()).put("date",selectedDate.toString()).put("title",title).put("time",time.text.toString().trim().ifBlank{"All day"}));saveEvents(a);render()}
        }.show()
    }
    private fun removeEvent(id:Long){val old=eventData();val a=JSONArray();for(i in 0 until old.length()){val o=old.optJSONObject(i)?:continue;if(o.optLong("id")!=id)a.put(o)};saveEvents(a)}
    private fun setDateShift(){
        android.app.AlertDialog.Builder(this).setTitle("Shift • "+selectedDate)
            .setItems(arrayOf("B shift","C shift","Week off","Clear")){_,i->
                val value=when(i){0->"B";1->"C";2->"OFF";else->"NOT_SET"}
                prefs.edit().putString("shift_"+selectedDate,value).apply()
                if(selectedDate==LocalDate.now())prefs.edit().putString("shift_type",value).apply()
                render()
            }.show()
    }
    private fun assignSelectedDates(){
        if(selectedDates.isEmpty()){Toast.makeText(this,"Select at least one date",Toast.LENGTH_SHORT).show();return}
        android.app.AlertDialog.Builder(this).setTitle("Assign shift to ${selectedDates.size} dates")
            .setItems(arrayOf("B shift","C shift","Week off","Clear assignments")){_,i->
                val value=when(i){0->"B";1->"C";2->"OFF";else->"NOT_SET"}
                val edit=prefs.edit()
                selectedDates.forEach{date->edit.putString("shift_"+date,value);if(date==LocalDate.now())edit.putString("shift_type",value)}
                edit.apply()
                val count=selectedDates.size;selectedDate=selectedDates.first();visibleMonth=YearMonth.from(selectedDate)
                selectedDates.clear();multiSelectMode=false;render()
                Toast.makeText(this,"Updated $count dates",Toast.LENGTH_SHORT).show()
            }.show()
    }
    private fun quickRoster(){
        val choices=arrayOf("B shift","C shift","Week off","Clear roster")
        android.app.AlertDialog.Builder(this).setTitle("Apply shift to consecutive dates")
            .setItems(choices){_,which->
                val type=when(which){0->"B";1->"C";2->"OFF";else->"NOT_SET"}
                val picker=android.app.DatePickerDialog(this,{_,year,month,day->
                    val start=LocalDate.of(year,month+1,day)
                    val count=NumberPicker(this).apply{minValue=1;maxValue=31;value=7;wrapSelectorWheel=false}
                    val wrap=v().apply{setPadding(dp(22),dp(8),dp(22),dp(4));addView(t("Number of consecutive days",14f,Color.WHITE,true));addView(count,LinearLayout.LayoutParams(-1,dp(90)))}
                    android.app.AlertDialog.Builder(this).setTitle("Roster duration").setView(wrap).setNegativeButton("Cancel",null).setPositiveButton("Apply"){_,_->
                        val edit=prefs.edit();for(offset in 0 until count.value){val date=start.plusDays(offset.toLong());edit.putString("shift_"+date,type);if(date==LocalDate.now())edit.putString("shift_type",type)};edit.apply()
                        selectedDate=start;visibleMonth=YearMonth.from(start);render();Toast.makeText(this,"Applied to ${count.value} dates",Toast.LENGTH_SHORT).show()
                    }.show()
                },selectedDate.year,selectedDate.monthValue-1,selectedDate.dayOfMonth)
                picker.show()
            }.show()
    }
    private fun waterReminderDialog(){
        val current=prefs.getInt("water_interval_hours",2).coerceIn(1,4)
        val value=t("Every $current hour(s)",16f,Color.WHITE,true)
        val slider=SeekBar(this).apply{max=3;progress=current-1}
        slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(seekBar:SeekBar?,progress:Int,fromUser:Boolean){value.text="Every ${progress+1} hour(s)"}
            override fun onStartTrackingTouch(seekBar:SeekBar?){}
            override fun onStopTrackingTouch(seekBar:SeekBar?){}
        })
        val body=v().apply{setPadding(dp(22),dp(8),dp(22),dp(4));addView(t("Reminder frequency",12f,muted));addView(value);addView(slider);addView(t("Daily reminders from 08:00 to 20:00",11f,muted))}
        android.app.AlertDialog.Builder(this).setTitle("Water reminder setup").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Set reminders"){_,_->
            val interval=slider.progress+1;prefs.edit().putInt("water_interval_hours",interval).apply();createWaterSet(interval);requestExact();render();Toast.makeText(this,"Water reminders set every $interval hour(s)",Toast.LENGTH_SHORT).show()
        }.show()
    }
    private fun createWaterSet(interval:Int){
        AlarmStore.all(this).filter{it.category=="WATER"}.forEach{AlarmStore.remove(this,it.id)}
        var hour=8
        while(hour<=20){AlarmStore.add(this,"Drink water","%02d:00".format(hour),"WATER");hour+=interval}
    }

    private fun alarmsPage(){
        content.addView(t("Your reminders",24f,Color.WHITE,true));content.addView(t("Daily alarms for shifts, meals and personal tasks.",13f,muted));content.addView(gap(10))
        val quick=card();quick.addView(t("QUICK SETUP",11f,Color.rgb(174,164,255),true));quick.addView(gap(8))
        val qr=h()
        qr.addView(btn("🍱 Set meal alarms",true).apply{setOnClickListener{addMealSet()}},LinearLayout.LayoutParams(0,dp(44),1f))
        qr.addView(View(this),LinearLayout.LayoutParams(dp(7),1))
        qr.addView(btn("💧 Water alarms").apply{setOnClickListener{waterReminderDialog()}},LinearLayout.LayoutParams(0,dp(44),1f))
        quick.addView(qr);quick.addView(gap(6));quick.addView(t("Meal and water controls stay here at the top, not buried at the bottom.",11f,muted));content.addView(quick);content.addView(gap(12))
        content.addView(btn("＋ Create alarm",true).apply{setOnClickListener{addAlarmDialog()}});content.addView(gap(10))
        val all=AlarmStore.all(this).sortedBy{it.time}
        if(all.isEmpty())content.addView(emptyCard("No reminders yet","Create your first alarm or add the meal reminder set."))
        all.forEach{a->
            val c=card();val r=h();val info=v()
            info.addView(t(a.time,24f,Color.WHITE,true));info.addView(t(a.title,15f,Color.WHITE,true));info.addView(t(if(a.category=="FOOD")"MEAL REMINDER" else if(a.category=="WATER")"WATER REMINDER" else if(a.category=="SHIFT")"SHIFT REMINDER" else "PERSONAL",10f,muted,true))
            r.addView(info,LinearLayout.LayoutParams(0,-2,1f));r.addView(Switch(this).apply{isChecked=a.enabled;setOnCheckedChangeListener{_,checked->AlarmStore.update(this@MainActivity,a.copy(enabled=checked));render()}})
            c.addView(r);c.addView(gap(8));val actions=h()
            actions.addView(btn("Edit").apply{setOnClickListener{editAlarm(a)}},LinearLayout.LayoutParams(0,dp(40),1f));actions.addView(View(this),LinearLayout.LayoutParams(dp(7),1))
            actions.addView(btn("Delete").apply{setOnClickListener{AlarmStore.remove(this@MainActivity,a.id);render()}},LinearLayout.LayoutParams(0,dp(40),1f))
            c.addView(actions);content.addView(c);content.addView(gap(9))
        }
    }

    private fun shiftPage(){
        content.addView(t("Shift & overtime",24f,Color.WHITE,true))
        content.addView(t("Plan B/C shifts, then record overtime against the actual date.",13f,muted))
        content.addView(gap(12))
        val c=card()
        c.addView(t("DEFAULT SHIFT TYPE",11f,gold,true));c.addView(gap(8))
        val types=h()
        listOf("B","C","OFF").forEach{type->
            types.addView(btn(if(type=="OFF")"WEEK OFF" else "$type SHIFT",shiftType()==type).apply{
                setOnClickListener{prefs.edit().putString("shift_type",type).apply();render()}
            },LinearLayout.LayoutParams(0,dp(46),1f))
            if(type!="OFF")types.addView(View(this),LinearLayout.LayoutParams(dp(6),1))
        }
        c.addView(types);c.addView(gap(12))
        c.addView(t("Shift start",11f,muted));c.addView(gap(4))
        c.addView(btn(shiftStart()).apply{setOnClickListener{pickTime(shiftStart()){val key=if(shiftType()=="C")"c_start" else "b_start";prefs.edit().putString(key,it).apply();render()}}})
        c.addView(gap(8));c.addView(t("Shift end",11f,muted));c.addView(gap(4))
        c.addView(btn(shiftEnd()).apply{setOnClickListener{pickTime(shiftEnd()){val key=if(shiftType()=="C")"c_end" else "b_end";prefs.edit().putString(key,it).apply();render()}}})
        c.addView(gap(10))
        c.addView(btn("Create / update shift alarms",true).apply{setOnClickListener{
            upsert("Shift starts",shiftStart(),"SHIFT");upsert("Shift ends",shiftEnd(),"SHIFT");requestExact();render()
        }})
        content.addView(c);content.addView(gap(11))
        val help=card()
        help.addView(t("MULTI-DATE ROSTER",12f,mint,true))
        help.addView(t("Open Calendar, long-press the first date, tap all other dates, then choose Assign shift. B, C, Week off and Clear are supported.",13f,Color.WHITE))
        content.addView(help);content.addView(gap(11))
        val ot=card()
        ot.addView(t("OVERTIME REGISTER",12f,gold,true));ot.addView(gap(5))
        ot.addView(t("Hourly OT is counted after your scheduled shift end. Full-day OT is logged separately.",12f,muted))
        ot.addView(gap(9))
        ot.addView(btn("＋ Add overtime entry",true).apply{setOnClickListener{otDialog(null)}})
        ot.addView(gap(10))
        val entries=otEntries().sortedByDescending{it.optString("date")}
        if(entries.isEmpty())ot.addView(t("No overtime entries yet.",13f,muted))
        entries.forEach{entry->
            val id=entry.optLong("id");val date=entry.optString("date")
            val kind=entry.optString("type");val hours=entry.optDouble("hours",0.0)
            val row=h();val info=v()
            info.addView(t(if(kind=="FULL_DAY")"FULL-DAY OT" else "HOURLY OT",12f,if(kind=="FULL_DAY")gold else mint,true))
            info.addView(t(date+"  •  "+hours.toString().removeSuffix(".0")+" hours",14f,Color.WHITE,true))
            if(kind=="HOURLY")info.addView(t("After shift end: "+entry.optString("start")+" → "+entry.optString("end"),11f,muted))
            if(entry.optString("note").isNotBlank())info.addView(t(entry.optString("note"),11f,muted))
            row.addView(info,LinearLayout.LayoutParams(0,-2,1f))
            row.addView(btn("Edit").apply{setOnClickListener{otDialog(entry)}},LinearLayout.LayoutParams(dp(58),dp(38)))
            row.addView(View(this),LinearLayout.LayoutParams(dp(5),1))
            row.addView(btn("×").apply{setOnClickListener{removeOt(id);render()}},LinearLayout.LayoutParams(dp(42),dp(38)))
            ot.addView(row);ot.addView(gap(9))
        }
        content.addView(ot)
    }
    private fun otEntries():List<JSONObject>{
        val a=try{JSONArray(prefs.getString("ot_entries","[]"))}catch(_:Exception){JSONArray()}
        return (0 until a.length()).mapNotNull{a.optJSONObject(it)}
    }
    private fun saveOtEntries(items:List<JSONObject>){
        val a=JSONArray();items.forEach{a.put(it)}
        prefs.edit().putString("ot_entries",a.toString()).apply()
    }
    private fun removeOt(id:Long){saveOtEntries(otEntries().filterNot{it.optLong("id")==id})}
    private fun otDialog(existing:JSONObject?){
        val type=existing?.optString("type")?:"HOURLY"
        val hours=EditText(this).apply{hint="OT hours (e.g. 1 or 8)";inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL;setTextColor(Color.WHITE);setHintTextColor(muted);setText(existing?.optString("hours","")?:"")}
        val note=EditText(this).apply{hint="Note (optional)";setTextColor(Color.WHITE);setHintTextColor(muted);setText(existing?.optString("note","")?:"")}
        val dateLabel=t("Date: "+(existing?.optString("date")?:selectedDate.toString()),13f,mint,true).apply{
            setPadding(0,dp(8),0,dp(8));isClickable=true
            setOnClickListener{
                val d=try{LocalDate.parse(text.toString().removePrefix("Date: "))}catch(_:Exception){selectedDate}
                android.app.DatePickerDialog(this@MainActivity,{_,year,month,day->
                    text="Date: "+LocalDate.of(year,month+1,day).toString()
                },d.year,d.monthValue-1,d.dayOfMonth).show()
            }
        }
        val types=arrayOf("Hourly OT after shift","Full-day OT")
        val current=if(type=="FULL_DAY")1 else 0
        val typeSpinner=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,types)
            setSelection(current)
        }
        val body=v().apply{setPadding(dp(20),dp(8),dp(20),dp(4));addView(dateLabel);addView(typeSpinner);addView(hours);addView(note)}
        android.app.AlertDialog.Builder(this).setTitle(if(existing==null)"Add overtime" else "Edit overtime")
            .setView(body).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
                val h=hours.text.toString().toDoubleOrNull()
                if(h==null||h<=0||h>24){Toast.makeText(this,"Enter OT hours between 0 and 24",Toast.LENGTH_SHORT).show();return@setPositiveButton}
                val chosenType=if(typeSpinner.selectedItemPosition==1)"FULL_DAY" else "HOURLY"
                val date=dateLabel.text.toString().removePrefix("Date: ")
                val assignedType=prefs.getString("shift_"+date,shiftType())?:"B"
                val startTime=shiftEnd(if(assignedType=="NOT_SET")shiftType() else assignedType)
                val endTime=try{LocalTime.parse(startTime).plusMinutes((h*60).toLong()).toString().take(5)}catch(_:Exception){startTime}
                val item=JSONObject().put("id",existing?.optLong("id")?:System.currentTimeMillis())
                    .put("date",date).put("type",chosenType).put("hours",h).put("note",note.text.toString().trim())
                    .put("start",if(chosenType=="HOURLY")startTime else "").put("end",if(chosenType=="HOURLY")endTime else "")
                val duplicate=otEntries().any{old->
                    old.optLong("id")!=item.optLong("id") && old.optString("date")==date &&
                        (chosenType=="FULL_DAY" && old.optString("type")=="FULL_DAY" ||
                         chosenType=="HOURLY" && old.optString("type")=="HOURLY" &&
                         old.optString("start")==item.optString("start") && old.optString("end")==item.optString("end"))
                }
                if(duplicate){Toast.makeText(this,"A matching OT entry already exists for this date.",Toast.LENGTH_LONG).show();return@setPositiveButton}
                val all=otEntries().filterNot{it.optLong("id")==item.optLong("id")}+item
                saveOtEntries(all);render()
            }.show()
    }
    private fun payPref(key:String,default:Float)=prefs.getFloat("pay_"+key,default)
    private fun payPage(){
        val month=visibleMonth
        val basic=payPref("basic",18300f).toDouble()
        val da=payPref("da",0f).toDouble()
        val salaryDays=payPref("days",22f).toDouble().coerceAtLeast(1.0)
        val hourlyRate=payPref("hourly",175f).toDouble()
        val fullDayRate=payPref("full_day",1600f).toDouble()
        val nightRate=payPref("night",50f).toDouble()
        val pf=payPref("pf",839f).toDouble()
        val esi=payPref("esi",0f).toDouble()
        val electricity=payPref("electricity",0f).toDouble()
        val water=payPref("water",0f).toDouble()
        val start=month.atDay(1);val end=month.atEndOfMonth()
        var bDays=0;var cDays=0;var offDays=0
        var date=start
        while(!date.isAfter(end)){
            val assigned=prefs.getString("shift_"+date.toString(),if(date==LocalDate.now())shiftType() else "NOT_SET")?:"NOT_SET"
            when(assigned){"B","DAY"->bDays++;"C","NIGHT"->cDays++;"OFF"->offDays++}
            date=date.plusDays(1)
        }
        val ot=otEntries().filter{it.optString("date").startsWith(month.toString())}
        val hourlyHours=ot.filter{it.optString("type")=="HOURLY"}.sumOf{it.optDouble("hours",0.0)}
        val fullDays=ot.count{it.optString("type")=="FULL_DAY"}
        val otPay=hourlyHours*hourlyRate+fullDays*fullDayRate
        val worked=bDays+cDays
        val basePay=(basic+da)/salaryDays*worked.coerceAtMost(salaryDays.toInt())
        val nightPay=cDays*nightRate
        val gross=basePay+otPay+nightPay
        val deductions=pf+esi+electricity+water
        val net=gross-deductions
        content.addView(t("Salary dashboard",24f,Color.WHITE,true))
        content.addView(t("Estimate from your saved roster and OT entries.",13f,muted))
        content.addView(gap(10))
        val monthCard=card();val mr=h()
        mr.addView(btn("‹").apply{setOnClickListener{visibleMonth=visibleMonth.minusMonths(1);render()}},LinearLayout.LayoutParams(dp(44),dp(40)))
        mr.addView(t(month.month.getDisplayName(TextStyle.FULL,Locale.ENGLISH)+" "+month.year,16f,Color.WHITE,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,-2,1f))
        mr.addView(btn("›").apply{setOnClickListener{visibleMonth=visibleMonth.plusMonths(1);render()}},LinearLayout.LayoutParams(dp(44),dp(40)))
        monthCard.addView(mr);content.addView(monthCard);content.addView(gap(9))
        val total=card()
        total.addView(t("ESTIMATED TAKE-HOME",11f,mint,true))
        total.addView(t("₹"+"%.2f".format(Locale.US,net),30f,Color.WHITE,true))
        total.addView(t("Gross ₹"+"%.2f".format(Locale.US,gross)+"  •  Deductions ₹"+"%.2f".format(Locale.US,deductions),11f,muted))
        content.addView(total);content.addView(gap(9))
        val attendance=card();attendance.addView(t("ATTENDANCE & OVERTIME",11f,Color.rgb(174,164,255),true));attendance.addView(gap(8))
        pLine(attendance,"B shifts","$bDays days")
        pLine(attendance,"C / night shifts","$cDays days")
        pLine(attendance,"Week offs","$offDays days")
        pLine(attendance,"Hourly OT","%.2f hours".format(Locale.US,hourlyHours))
        pLine(attendance,"Full-day OT","$fullDays entries")
        content.addView(attendance);content.addView(gap(9))
        val breakdown=card();breakdown.addView(t("PAY BREAKDOWN",11f,gold,true));breakdown.addView(gap(8))
        pLine(breakdown,"Basic + DA","₹"+"%.2f".format(Locale.US,basePay))
        pLine(breakdown,"Hourly + full-day OT","₹"+"%.2f".format(Locale.US,otPay))
        pLine(breakdown,"Night allowance","₹"+"%.2f".format(Locale.US,nightPay))
        pLine(breakdown,"PF / ESI","₹"+"%.2f".format(Locale.US,pf+esi))
        pLine(breakdown,"Electricity / hot water","₹"+"%.2f".format(Locale.US,electricity+water))
        content.addView(breakdown);content.addView(gap(9))
        content.addView(btn("⚙ Salary settings",true).apply{setOnClickListener{salarySettings()}})
        content.addView(gap(7))
        content.addView(btn("Export monthly report (CSV)").apply{setOnClickListener{exportSalaryCsv(month.toString(),bDays,cDays,offDays,hourlyHours,fullDays,basePay,otPay,nightPay,deductions,net)}})
        content.addView(gap(8))
        content.addView(t("Estimate only. Enter actual paid days and deductions in Salary settings. Existing calendar, alarms, tasks and OT data remain stored separately.",11f,muted))
    }
    private fun salarySettings(){
        val fields=listOf(
            Triple("basic","Monthly basic salary (₹)",18300f),Triple("da","Monthly DA (₹)",0f),
            Triple("days","Paid working days per month",22f),Triple("hourly","Hourly OT rate (₹)",175f),
            Triple("full_day","Full-day OT rate (₹)",1600f),Triple("night","Night shift allowance per C shift (₹)",50f),
            Triple("pf","Monthly PF deduction (₹)",839f),Triple("esi","Monthly ESI deduction (₹)",0f),
            Triple("electricity","Electricity deduction (₹)",0f),Triple("water","Hot-water deduction (₹)",0f)
        )
        val inputs=fields.map{(key,label,default)->
            val input=EditText(this).apply{
                hint=label;setSingleLine(true);inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
                setTextColor(Color.WHITE);setHintTextColor(muted)
                setText(payPref(key,default).let{if(it%1f==0f)it.toInt().toString() else it.toString()})
            }
            key to input
        }
        val body=ScrollView(this).apply{isFillViewport=true}
        val column=v().apply{setPadding(dp(20),dp(8),dp(20),dp(8))}
        inputs.forEach{(key,input)->column.addView(t(fields.first{it.first==key}.second,11f,muted));column.addView(input);column.addView(gap(7))}
        body.addView(column)
        android.app.AlertDialog.Builder(this).setTitle("Salary & OT rates").setView(body)
            .setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->
                val edit=prefs.edit()
                inputs.forEach{(key,input)->val value=input.text.toString().toFloatOrNull();if(value!=null&&value>=0f)edit.putFloat("pay_"+key,value)}
                edit.apply();render()
            }.show()
    }
    private fun exportSalaryCsv(month:String,b:Int,c:Int,off:Int,hours:Double,full:Int,base:Double,ot:Double,night:Double,deductions:Double,net:Double){
        val csv="Metric,Value\\nMonth,$month\\nB shifts,$b\\nC shifts,$c\\nWeek offs,$off\\nHourly OT hours,$hours\\nFull-day OT entries,$full\\nBasic + DA,%.2f\\nOT earnings,%.2f\\nNight allowance,%.2f\\nDeductions,%.2f\\nEstimated take-home,%.2f\\n".format(Locale.US,base,ot,night,deductions,net)
        val send=Intent(Intent.ACTION_SEND).apply{type="text/csv";putExtra(Intent.EXTRA_SUBJECT,"Boltt Shift salary report - $month");putExtra(Intent.EXTRA_TEXT,csv)}
        startActivity(Intent.createChooser(send,"Share salary report"))
    }
    private fun routinePage(){
        content.addView(t("Daily routine",24f,Color.WHITE,true));content.addView(t("Checklist for workdays and rest days.",13f,muted));content.addView(gap(12))
        content.addView(btn("＋ Add task",true).apply{setOnClickListener{addTask()}});content.addView(gap(9))
        val tasks=loadTasks()
        if(tasks.length()==0)content.addView(emptyCard("Checklist clear","Add tasks like pack ID card, carry water, charge phone or prepare meals."))
        for(i in 0 until tasks.length()){
            val o=tasks.optJSONObject(i)?:continue;val id=o.optLong("id");val c=card();val r=h()
            r.addView(CheckBox(this).apply{text=o.optString("title");setTextColor(Color.WHITE);isChecked=o.optBoolean("done");buttonTintList=android.content.res.ColorStateList.valueOf(mint);setOnCheckedChangeListener{_,checked->updateTask(id,checked)}},LinearLayout.LayoutParams(0,-2,1f))
            r.addView(t("⋮",22f,muted).apply{setOnClickListener{taskOptions(id,o.optString("title"))}});c.addView(r);content.addView(c);content.addView(gap(7))
        }
        val c=card();c.addView(t("OVERTIME REGISTER",11f,gold,true));c.addView(t("Track hourly and full-day OT with editable entries.",13f,muted));c.addView(gap(8))
        c.addView(btn("Open OT register",true).apply{setOnClickListener{tab="SHIFT";render()}});content.addView(c)
    }
    private fun emptyCard(a:String,b:String):View=card().apply{addView(t(a,17f,Color.WHITE,true));addView(t(b,13f,muted))}
    private fun addAlarmDialog(){val input=EditText(this).apply{hint="Reminder name";setTextColor(Color.WHITE)};android.app.AlertDialog.Builder(this).setTitle("New reminder").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Continue"){_,_->pickTime("07:00"){AlarmStore.add(this,input.text.toString().trim().ifBlank{"Daily reminder"},it,"CUSTOM");requestExact();render()}}.show()}
    private fun editAlarm(a:ShiftAlarm){val input=EditText(this).apply{setText(a.title);setTextColor(Color.WHITE)};android.app.AlertDialog.Builder(this).setTitle("Edit reminder").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Continue"){_,_->pickTime(a.time){AlarmStore.update(this,a.copy(title=input.text.toString().trim().ifBlank{a.title},time=it));render()}}.show()}
    private fun addMealSet(){
        val existing=AlarmStore.all(this).filter{it.category=="FOOD"}
        if(existing.isNotEmpty()){
            tab="ALARMS";render();Toast.makeText(this,"Meal alarms are already set. Edit or delete them below.",Toast.LENGTH_LONG).show();return
        }
        AlarmStore.add(this,"Breakfast / meal 1","07:30","FOOD");AlarmStore.add(this,"Lunch / meal 2","13:00","FOOD");AlarmStore.add(this,"Dinner / meal 3","20:30","FOOD");requestExact();tab="ALARMS";render()
    }
    private fun upsert(title:String,time:String,cat:String){val old=AlarmStore.all(this).firstOrNull{it.title==title};if(old==null)AlarmStore.add(this,title,time,cat)else AlarmStore.update(this,old.copy(time=time,enabled=true))}
    private fun requestExact(){if(Build.VERSION.SDK_INT>=31){val m=getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager;if(!m.canScheduleExactAlarms())try{startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName")))}catch(_:Exception){}}}
    override fun onResume(){super.onResume();AlarmScheduler.rescheduleAll(this)}
    private fun pickTime(current:String,done:(String)->Unit){val p=current.split(":");TimePickerDialog(this,{_,hh,mm->done("%02d:%02d".format(hh,mm))},p[0].toIntOrNull()?:7,p.getOrNull(1)?.toIntOrNull()?:0,true).show()}
    private fun loadTasks():JSONArray{val today=LocalDate.now().toString();val a=try{JSONArray(prefs.getString("tasks","[]"))}catch(_:Exception){JSONArray()};if(prefs.getString("task_date","")!=today){for(i in 0 until a.length())a.optJSONObject(i)?.put("done",false);prefs.edit().putString("task_date",today).apply();saveTasks(a)};return a}
    private fun saveTasks(a:JSONArray){prefs.edit().putString("tasks",a.toString()).apply()}
    private fun addTask(){val input=EditText(this).apply{hint="Task name";setTextColor(Color.WHITE)};android.app.AlertDialog.Builder(this).setTitle("Add routine task").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->val s=input.text.toString().trim();if(s.isNotEmpty()){val a=loadTasks();a.put(JSONObject().put("id",System.currentTimeMillis()).put("title",s).put("done",false));saveTasks(a);render()}}.show()}
    private fun updateTask(id:Long,done:Boolean){val a=loadTasks();for(i in 0 until a.length()){val o=a.optJSONObject(i)?:continue;if(o.optLong("id")==id)o.put("done",done)};saveTasks(a)}
    private fun taskOptions(id:Long,title:String){android.app.AlertDialog.Builder(this).setTitle(title).setItems(arrayOf("Rename","Delete")){_,which->if(which==0){val input=EditText(this).apply{setText(title)};android.app.AlertDialog.Builder(this).setTitle("Rename").setView(input).setNegativeButton("Cancel",null).setPositiveButton("Save"){_,_->val a=loadTasks();for(i in 0 until a.length()){val o=a.optJSONObject(i)?:continue;if(o.optLong("id")==id)o.put("title",input.text.toString())};saveTasks(a);render()}.show()}else{val old=loadTasks();val a=JSONArray();for(i in 0 until old.length()){val o=old.optJSONObject(i)?:continue;if(o.optLong("id")!=id)a.put(o)};saveTasks(a);render()}}.show()}
}