    private static long wall(){return System.currentTimeMillis();}
    private static long elapsed(){return android.os.SystemClock.elapsedRealtime();}

    /** Read-only fast path. An old poll cannot expire a new session. */
    private static long remaining(){
        while(active){
            LogWindow w=window;
            long left=w.left(wall(),elapsed());
            if(left>0)return left;
            synchronized(Trace.class){
                if(w!=window)continue;
                persist(LogWindow.off(w.minutes));
                return 0;
            }
        }
        return 0;
    }
    public static boolean on(){return active && remaining()>0;}
    public static int minutesLeft(){
        long ms=remaining();
        return ms==LogWindow.FOREVER?-1:(int)((ms+59999)/60000);
    }
    public static long nextUpdate(){
        long ms=remaining();
        return ms==0 || ms==LogWindow.FOREVER?0:(ms-1)%60000+1;
    }
    public static int selection(){return LogWindow.index(window.minutes);}
    public static String[] labels(boolean ja){return LogWindow.labels(ja);}
    public static String selected(boolean ja){return labels(ja)[selection()];}
    public static String detail(boolean ja){
        int left=minutesLeft();
        if(left<0)return ja?"手動でオフにするまで記録します。":"Recording continuously until you turn it off.";
        if(left>0)return ja?"記録中・残り "+LogWindow.time(left,true):
                "Recording · "+LogWindow.time(left,false)+" left";
        return ja?"診断情報をこの端末だけに記録します。アカウント、チャンネル、チャット本文は記録しません。":
                "Stores diagnostics on this phone. Excludes account, channel and chat text.";
    }
    public static String started(boolean ja){
        if(window.minutes==0)return ja?"手動で停止するまで記録します。":"Recording until you turn it off.";
        String length=selected(ja);
        return ja?length+" 記録します。":"Recording for "+length+".";
    }
    private static String duration(){
        return window.minutes==0?"continuously until stopped":"for "+selected(false);
    }

    // Only an explicit Start or a change made while running can turn recording on.
    public static synchronized void start(Context context){
        preferences(context);
        persist(LogWindow.start(window.minutes,wall(),elapsed()));
        write(line("detailed log on "+duration()+"; "+facts(context)));
    }
    public static synchronized void stop(Context context){
        preferences(context);
        boolean was=on();
        persist(LogWindow.off(window.minutes));
        if(was)write(line("detailed log off"));
    }
    public static synchronized boolean select(Context context,int option){
        if(option<0 || option>=LogWindow.LENGTHS.length)return false;
        preferences(context);
        int minutes=LogWindow.LENGTHS[option];
        if(minutes==window.minutes)return false;
        boolean running=on();
        persist(running?LogWindow.start(minutes,wall(),elapsed()):LogWindow.off(minutes));
        if(running)write(line("detailed log duration changed · recording "+duration()+" from now"));
        return true;
    }
    private static void preferences(Context context){
        if(store==null)attach(context);
    }
    public static synchronized void attach(Context context){
        store=context.getSharedPreferences(Journal.FILE, Context.MODE_PRIVATE);
        int length=30;
        long end=0;
        try{
            length=store.getInt(LENGTH,30);
            end=store.getLong(UNTIL,0);
        }catch(ClassCastException invalid){
            length=30;end=0;store.edit().remove(LENGTH).remove(UNTIL).apply();
        }
        LogWindow next=LogWindow.load(length,end,wall(),elapsed());
        window=next;
        active=next.until!=0;
        if(end!=next.until || length!=next.minutes)persist(next);
        if(active)write(line("started; detailed log "+duration()+"; "+facts(context)));
    }
    private static void persist(LogWindow value){
        SharedPreferences.Editor edit=store.edit().putInt(LENGTH,value.minutes);
        if(value.until==0)edit.remove(UNTIL);
        else edit.putLong(UNTIL,value.until);
        edit.apply();
        window=value;
        active=value.until!=0;
    }
    /** Check availability after any pending writes or clears, without reading megabytes on each menu visit. */
    public static boolean empty(){
        File target=file();
        if(target==null)return true;
        try{return WRITER.submit(() -> target.length()==0).get();}
        catch(InterruptedException stopped){Thread.currentThread().interrupt();return true;}
        catch(ExecutionException failed){return true;}
    }

