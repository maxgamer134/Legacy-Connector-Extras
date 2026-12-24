package org.kylebeep.legacyconnector.extras.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class SideBySideTest {
    /** EnderCore's {@code com.enderio.core.common.util} is in both versions' jars: the plain name is the 1.7.10 one, so the moved copy is asked first. */
    @Test
    void movedCopyComesBeforeThePlainName() {
        assertEquals(List.of("legacyconnector_relocated.v1_12_2.com.enderio.core.common.util.NNList",
                "legacyconnector_relocated.sbs_1_12_2.com.enderio.core.common.util.NNList",
                "com.enderio.core.common.util.NNList"), SideBySide.names("1_12_2", "com.enderio.core.common.util.NNList"));
    }
}
