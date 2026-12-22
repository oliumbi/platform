package ch.oliumbi.platform.jublawoma.members;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public/jublawoma")
public class MembersController {

    private final MembersService members;

    public MembersController(MembersService members) {
        this.members = members;
    }

    @GetMapping("/members")
    public MembersResponse members() {
        return members.all();
    }
}
