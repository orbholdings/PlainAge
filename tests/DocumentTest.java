package uk.co.plainage.preview;
import java.time.*;
public class DocumentTest{
    public static void main(String[] args){
        LocalDate now=LocalDate.of(2026,12,15);
        String sample="L898902C36UTO7408122F1204159ZE184226B<<<<<10";
        assert LocalDate.of(1974,8,12).equals(Document.date(sample,0,now));
        assert Document.date(sample.replace("740","750"),0,now)==null;
        assert Document.date("4a. 15.12.1990",1,now)==null;
        assert Document.date("DOB 31-02-2000",2,now)==null;
        assert Document.date("DOB 01/01/2000 DOB 01/01/2010",2,now)==null;
        assert Document.date("DOB 01/01/2030",2,now)==null;
        assert Document.meets(Document.date("3. 15.12.2008 UK",1,now),18,now);
        assert !Document.meets(Document.date("Date of birth: 16/12/2008",2,now),18,now);
        System.out.println("Document tests passed");
    }
}
