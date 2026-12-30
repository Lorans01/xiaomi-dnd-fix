package io.github.lorans01.dndfix;
import android.os.Bundle;
interface IPolicy {
    Bundle inspect(int action, long ticket, int acknowledgement) = 2;
    void destroy() = 16777114;
}
