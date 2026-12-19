package org.shortsscenestudio.app;
import org.junit.Test;
import java.util.List;
import static org.junit.Assert.*;
public class ScenePlannerTest {
 @Test public void multilingual(){var s=ScenePlanner.plan("Hello world. आसमान नीला है। Namaste dost!",10,"Science");assertEquals(3,s.size());assertEquals("आसमान नीला है।",s.get(1).text);}
 @Test public void contiguous(){for(int sec=3;sec<=180;sec++){var s=ScenePlanner.plan("A short scene. Another longer scene. Last.",sec,"Stickman");int end=0;for(var a:s){assertEquals(end,a.startMs);assertTrue(a.endMs-a.startMs>=500);end=a.endMs;}assertEquals(sec*1000,end);}}
 @Test public void subtitles(){assertEquals("1\n00:00:00,000 --> 00:00:03,000\nHello\n\n",ScenePlanner.srt(ScenePlanner.plan("Hello",3,"Stickman")));}
 @Test public void lookup(){var s=ScenePlanner.plan("One. Two.",4,"Stickman");assertSame(s.get(1),ScenePlanner.at(s,2000));assertSame(s.get(1),ScenePlanner.at(s,5000));}
 @Test public void highlight(){var s=ScenePlanner.plan("One two three.",3,"Science").get(0);assertEquals(0,ScenePlanner.activeWord(s,-5));assertEquals(1,ScenePlanner.activeWord(s,1000));assertEquals(2,ScenePlanner.activeWord(s,3000));}
 @Test(expected=IllegalArgumentException.class) public void rejectsEmpty(){ScenePlanner.plan(" ",10,"Stickman");}
 @Test(expected=IllegalArgumentException.class) public void rejectsDuration(){ScenePlanner.plan("Hello",181,"Stickman");}
 @Test(expected=IllegalArgumentException.class) public void rejectsOverfull(){ScenePlanner.plan("A. ".repeat(8),3,"Stickman");}
}
