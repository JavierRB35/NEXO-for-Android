package com.jruiz.nexo.backup;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Decide qué versiones locales se conservan: las más recientes, una por hora durante dos días
 * y una por día durante un mes. Nunca baja de {@link #MIN_KEPT}, aunque se supere el espacio.
 */
final class BackupRetention {
    static final int MIN_KEPT=3;
    static final int RECENT=20;
    static final int HOURLY_HOURS=48;
    static final int DAILY_DAYS=30;

    static final class Version {
        final long createdAt,size;
        Version(long createdAt,long size){this.createdAt=createdAt;this.size=size;}
    }
    private BackupRetention(){}

    /** @param versions ordenadas de más nueva a más antigua. */
    static List<Version> expired(List<Version> versions,long now,ZoneId zone,long maxBytes){
        List<Version> expired=new ArrayList<>();
        Set<String> slots=new HashSet<>();
        long used=0;
        boolean full=false;
        for(int i=0;i<versions.size();i++){
            Version version=versions.get(i);
            Instant created=Instant.ofEpochMilli(version.createdAt);
            long hours=ChronoUnit.HOURS.between(created,Instant.ofEpochMilli(now));
            // Ambas marcas se consumen siempre: la versión más nueva de cada hora o día es la que queda.
            boolean firstOfHour=slots.add("h"+created.atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.HOURS));
            boolean firstOfDay=slots.add("d"+created.atZone(zone).toLocalDate());
            boolean keep=i<RECENT||(hours<HOURLY_HOURS&&firstOfHour)||(hours<DAILY_DAYS*24L&&firstOfDay);
            if(i>=MIN_KEPT){
                if(keep&&used+version.size>maxBytes)full=true;
                if(full)keep=false;
            }
            if(keep)used+=version.size;
            else expired.add(version);
        }
        return expired;
    }
}
