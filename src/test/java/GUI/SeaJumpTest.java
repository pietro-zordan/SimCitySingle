package GUI;

import audio.SoundManager;
import javafx.geometry.BoundingBox;
import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SeaJumpTest
{
    @Test
    void everyFifteenthJumpIsAcrobatic()
    {
        for (int jump = 1; jump <= 46; jump++)
        {
            boolean expected = jump == 15 || jump == 30 || jump == 45;
            assertEquals(expected, SeaJump.isAcrobatic(jump - 1));
        }
    }

    @Test
    void oneFullRollBetweenTakeoffAndLanding()
    {
        assertEquals(0, SeaJump.rollAngle(0.20));
        assertEquals(Math.PI, SeaJump.rollAngle(0.50), 1e-9);
        assertEquals(2 * Math.PI, SeaJump.rollAngle(0.80), 1e-9);
        for (int i = 1; i <= 100; i++)
        {
            assertTrue(SeaJump.rollAngle(i / 100.0) >= SeaJump.rollAngle((i - 1) / 100.0));
        }
    }

    @Test
    void splashSoundsFollowContactEvenWhenResizedOrRolling()
    {
        SoundManager audio = mock(SoundManager.class);
        SeaJump jump = new SeaJump(new Canvas(1400, 900).getGraphicsContext2D(), audio);
        var coast = new BoundingBox(421, 144, 558, 558);
        jump.draw(0.54, 1400, 900, coast);
        verifyNoInteractions(audio);
        jump.draw(0.56, 1400, 900, coast);
        jump.draw(0.56, 1400, 900, coast);
        jump.draw(1.40, 1400, 900, coast);
        verify(audio).playSeaBreach();
        verifyNoMoreInteractions(audio);
        jump.draw(2.10, 1400, 900, coast);
        jump.draw(2.10, 1400, 900, coast);
        verify(audio).playSeaPlunge(false);

        // Al quindicesimo salto il mostro è ancora in aria dopo 2,10 secondi.
        double roll = 14 * 3.35;
        jump.draw(roll + 0.6, 1400, 900, coast);
        jump.draw(roll + 2.10, 1400, 900, coast);
        verify(audio, times(2)).playSeaBreach();
        verifyNoMoreInteractions(audio);
        jump.draw(roll + 2.50, 1400, 900, coast);
        verify(audio).playSeaPlunge(true);
        verifyNoMoreInteractions(audio);
    }

    @Test
    void jumpUsesALocalCanvasThatFollowsTheWindowSize()
    {
        Canvas layer = new Canvas();
        var jump = new SeaJump(layer.getGraphicsContext2D(), mock(SoundManager.class));
        jump.draw(1.2, 1400, 900, new BoundingBox(421, 144, 558, 558));
        double width = layer.getWidth();
        double height = layer.getHeight();
        assertTrue(width > 0 && width < 700);
        assertTrue(height > 0 && height < 450);
        jump.draw(1.3, 1400, 900, new BoundingBox(421, 144, 558, 558));
        assertEquals(width, layer.getWidth());
        assertEquals(height, layer.getHeight());
        jump.draw(1.3, 700, 450, new BoundingBox(210.5, 72, 279, 279));
        assertEquals(width / 2, layer.getWidth(), 1);
        assertEquals(height / 2, layer.getHeight(), 1);
    }

    @Test
    void firstSplashStartsOnTheRipplesAndTravelsAwayFromTheCity()
    {
        var coast = new BoundingBox(456, 144, 565, 565);
        var layer = new Canvas();
        var jump = new SeaJump(layer.getGraphicsContext2D(), mock(SoundManager.class));
        for (var origin : new Point2D[]{new Point2D(370, 400), new Point2D(1090, 530),
                new Point2D(580, 105), new Point2D(900, 85)})
        {
            jump.reset();
            jump.opening(0.55, 1400, 900, coast, origin);
            boolean above = origin.getY() < coast.getMinY();
            double travel = above ? 420 : 238;
            double scale = SeaJump.monsterScale(1400, 900);
            assertEquals(scale, layer.getWidth() / (travel + 300), 0.005);
            double center = layer.getLayoutX() + layer.getWidth() / 2;
            double direction = origin.getX() < 700 ? -1 : 1;
            if (above) direction = -direction;
            // Le dimensioni del Canvas sono arrotondate al pixel superiore.
            assertEquals(origin.getX(), center - direction * 0.37 * travel * scale, 1);
            double waterline = layer.getLayoutY() + layer.getHeight() - Math.ceil(56 * scale);
            assertEquals(origin.getY(), waterline, 1);
        }
    }

    @Test
    void shallowOpeningStillSplashesAndUsesTheSameScaleAsAHighJump()
    {
        var audio = mock(SoundManager.class);
        var coast = new BoundingBox(421, 144, 558, 558);
        var layer = new Canvas();
        var jump = new SeaJump(layer.getGraphicsContext2D(), audio);
        var origin = new Point2D(640, 90);
        jump.opening(0.6, 1400, 900, coast, origin);
        double first = layer.getWidth() / (420 + 300);
        jump.opening(2.4, 1400, 900, coast, origin);
        verify(audio).playSeaBreach();
        verify(audio).playSeaPlunge(false);
        jump.draw(14 * SeaJump.INTERVAL + 1.4, 1400, 900, coast);
        double rolling = layer.getWidth() / (238 + 300);
        assertEquals(first, rolling, 0.005);
        assertEquals(first, SeaJump.monsterScale(1400, 900), 0.005);
    }

    @Test
    void huntKeepsTheJumpScaleEvenNearTheTopOfTheWindow()
    {
        var sea = mock(DayNightView.class);
        var harbor = new HarborView();
        var market = mock(CargoView.class);
        var coast = new BoundingBox(430, 60, 619, 619);
        var order = new model.PortTrade.Order(java.util.Map.of(model.Product.CLOTHING, 50));
        when(sea.harbor()).thenReturn(harbor);
        when(sea.seconds()).thenReturn(6.0);
        when(market.ready()).thenReturn(true);
        when(market.approach(0, 7)).thenReturn(order, (model.PortTrade.Order) null);
        harbor.connect(market);
        harbor.reset(619, 619, 31);
        harbor.updateCell(0, 7, true);
        for (double t : new double[]{0, 6})
            harbor.draw(1400, 900, coast, coast, t, 0, 0);

        var sound = mock(SoundManager.class);
        var hunt = new SeaHunt(sound, loss -> {});
        assertTrue(hunt.draw(0.7, sea, 1400, 900, coast));
        double scale = SeaJump.monsterScale(1400, 900);
        assertEquals(scale, Math.abs(hunt.getScaleX()));
        assertEquals(scale, hunt.getScaleY());
        verify(sound, never()).playBite(any(), anyDouble());
        when(market.cancel(0, 7, order)).thenReturn(true);
        for (double t : new double[]{1.14, 1.16, 1.33, 1.55}) hunt.draw(t, sea, 1400, 900, coast);
        verify(sound).playBite(eq(SoundManager.Vessel.CARGO), anyDouble());
    }

    @Test
    void eachLeisureHullHasItsOwnBite()
    {
        var grid = new BoundingBox(430, 60, 619, 619);
        var sea = mock(DayNightView.class);
        when(sea.harbor()).thenReturn(new HarborView());
        var boats = new BoatTraffic(53);
        when(sea.boats()).thenReturn(boats);
        var audio = mock(SoundManager.class);
        var hunt = new SeaHunt(audio, loss -> fail());
        for (double now : new double[]{20, 72, 125})
        {
            boats.draw(1400, 900, grid, 30, now, 0, 0, 0);
            hunt.reset();
            for (double t : new double[]{0.4, 1, 1.16, 1.45}) assertTrue(hunt.draw(t, sea, 1400, 900, grid));
            assertNull(boats.passingTrip());
        }
        for (var vessel : new SoundManager.Vessel[]{SoundManager.Vessel.YACHT,
                SoundManager.Vessel.SPEEDBOAT, SoundManager.Vessel.SAIL})
            verify(audio).playBite(eq(vessel), anyDouble());
    }
}
