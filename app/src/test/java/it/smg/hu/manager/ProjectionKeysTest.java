package it.smg.hu.manager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProjectionKeysTest {
    @Test public void backIsNegotiatedEvenWithoutWheelMapping() {
        assertArrayEquals(new int[]{4}, ProjectionKeys.advertised(Collections.emptyList()));
        assertArrayEquals(new int[]{87,4}, ProjectionKeys.advertised(Arrays.asList(87,4,4)));
    }

    @Test public void androidAndHondaKeysAreSeparateFromTalkAndSource() {
        for (int key : new int[]{4,-65527,-65524}) assertTrue(ProjectionKeys.isBack(key));
        for (int key : new int[]{-65531,-65526,-65522,84,85}) assertFalse(ProjectionKeys.isBack(key));
    }

    @Test public void shortPressOnlyForwardsBack() {
        List<Integer> events = new ArrayList<>();
        WheelKeys.Output out = (action, code) -> events.add(action == 0 ? code : -code);
        ProjectionKeys.dispatch(false, () -> ProjectionKeys.clickBack(out), () -> fail("Unexpected exit UI"));
        assertEquals(Arrays.asList(4,-4), events);
    }

    @Test public void longPressOnlyOffersExit() {
        List<String> events = new ArrayList<>();
        ProjectionKeys.dispatch(true, () -> fail("Unexpected Android Auto back"), () -> events.add("offer"));
        assertEquals(Collections.singletonList("offer"), events);
    }
}
