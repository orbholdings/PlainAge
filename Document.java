package uk.co.plainage.preview;
import java.time.*;
import java.util.*;
import java.util.regex.*;
final class Document {
    static boolean check(String field,char digit){
        int sum=0,i=0;
        for(char c:field.toCharArray()){
            int value=c=='<'?0:Character.digit(c,36);
            if(value<0)return false;
            sum+=value*new int[]{7,3,1}[i++%3];
        }
        return digit=='0'+sum%10;
    }
    static LocalDate date(String text,int mode,LocalDate today){
        String raw=text.toUpperCase(Locale.ROOT);
        Set<LocalDate> dates=new HashSet<>();
        try{
            if(mode==0){
                for(String line:raw.split("\n")){
                    String m=line.replaceAll("\\s","");
                    if(!m.matches("[A-Z0-9<]{44}"))continue;
                    if(!check(m.substring(0,9),m.charAt(9))||!check(m.substring(13,19),m.charAt(19))
                       ||!check(m.substring(21,27),m.charAt(27))
                       ||!check(m.substring(0,10)+m.substring(13,20)+m.substring(21,43),m.charAt(43)))return null;
                    String dob=m.substring(13,19);
                    int year=today.getYear()/100*100+Integer.parseInt(dob.substring(0,2));
                    if(year>today.getYear())year-=100;
                    dates.add(LocalDate.of(year,Integer.parseInt(dob.substring(2,4)),Integer.parseInt(dob.substring(4))));
                }
            }else{
                String label=mode==1?"(?:^|\\s)3[.)]?\\s+":"\\b(?:DATE OF BIRTH|DOB|BIRTH DATE)\\s*[:.]?\\s*";
                Matcher match=Pattern.compile(label+"(\\d{2})[ ./-](\\d{2})[ ./-](\\d{4})\\b").matcher(raw);
                while(match.find())dates.add(LocalDate.of(Integer.parseInt(match.group(3)),Integer.parseInt(match.group(2)),Integer.parseInt(match.group(1))));
            }
        }catch(RuntimeException e){return null;}
        if(dates.size()!=1)return null;
        LocalDate date=dates.iterator().next();
        return date.isAfter(today)||date.isBefore(today.minusYears(120))?null:date;
    }
    static boolean meets(LocalDate birth,int years,LocalDate today){return !birth.isAfter(today.minusYears(years));}
}
