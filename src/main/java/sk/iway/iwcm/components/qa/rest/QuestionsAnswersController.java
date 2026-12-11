package sk.iway.iwcm.components.qa.rest;

import java.io.IOException;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

import sk.iway.iwcm.qa.QABean;
import sk.iway.iwcm.qa.QADB;

/**
 * Called by URL /qa.add.do as original Struts URL for adding qa question
 */
@Controller
public class QuestionsAnswersController {
    @RequestMapping("/qa.add.struts")
    public String addQuestion(QABean bean, HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        return QADB.addQuestion(bean, request, response);
    }
}
