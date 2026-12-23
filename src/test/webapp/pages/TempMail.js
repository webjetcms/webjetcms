const { I } = inject();

const fexPost = require("./TempMail-fexpost");
const mailSac = require("./TempMail-mailsac");
const noopmail = require("./TempMail-noopmail");
const verify32 = require("./TempMail-verify32");

/**
 * Funkcie pre pracu s https://tempmail.plus
 */

module.exports = {

    /**
     * If you change TempMail provider, run this SQL to update users in database:
     *
     * UPDATE users SET email = REPLACE(email, '@mailsac.com', '@fexpost.com') WHERE email LIKE '%@mailsac.com';
     * UPDATE form_settings SET recipients = REPLACE(recipients, '@mailsac.com', '@fexpost.com') WHERE recipients LIKE '%@mailsac.com';
     *
     * @returns TempMail provider implementation
     */
    getTempmailProvider() {
        var provider = process.env.CODECEPT_TEMPMAIL_PROVIDER;
        if (provider === "fexpost") {
            return fexPost;
        } else if (provider === "mailsac") {
            return mailSac;
        } else if (provider === "noopmail") {
            return noopmail;
        } else if (provider === "verify32") {
            return verify32;
        }
        //default - do not forget update DB with SQL above
        return fexPost;
    },

    /**
     * @returns domain name with @ sign, e.g. "@fexpost.com"
     */
    getTempMailDomain() {
        var provider = this.getTempmailProvider();
        if (provider && provider.getTempMailDomain) {
            return provider.getTempMailDomain();
        }
        return "@fexpost.com";
    },

    /**
     * Prihlási sa do TempMail a zobrazí e-maily.
     * @param {string} name - Názov e-mailového účtu.
     * @param {string} [emailDomain="fexpost.com"] - Doména e-mailového účtu, predvolene "fexpost.com".
     */
    async login(name, emailDomain){
        var provider = this.getTempmailProvider();
        if (provider) {
            if (typeof emailDomain === 'undefined') {
                emailDomain = provider.getTempMailDomain().substring(1); //remove leading '@'
            }

            return provider.login(name, emailDomain);
        }
    },

    /**
     * Otvorí najnovší email v inboxe.
     * Je potrebné zavolať TempMail.login() predtým
     */
    openLatestEmail(){
        var provider = this.getTempmailProvider();
        if (provider) {
            return provider.openLatestEmail();
        }
    },

    /**
     * Skontroluje, či je e-mailová schránka prázdna.
     * @returns {boolean} Vracia `true`, ak je e-mailová schránka prázdna (t.j. ak nie sú žiadne viditeľné e-maily na vymazanie); inak `false`.
     */
    async isInboxEmpty() {
        var provider = this.getTempmailProvider();
        if (provider) {
            return provider.isInboxEmpty();
        }
    },

    /**
     * Zatvorí otvorený email.
     * Je potrebné zavolať TempMail.login() predtým
     */
    closeEmail(){
        var provider = this.getTempmailProvider();
        if (provider) {
            return provider.closeEmail();
        }
    },

    /**
     * Delete currently opened email
     */
    deleteCurrentEmail() {
        I.say('Mazem aktualny email');
        var provider = this.getTempmailProvider();
        if (provider) {
            return provider.deleteCurrentEmail();
        }
    },

    /** Run body checks in the message document, then return to the mailbox for headers and actions. */
    withinContent(callback) {
        const provider = this.getTempmailProvider();
        if (provider.withinContent) return provider.withinContent(callback);
        return callback(provider.getContentSelector());
    },

    /** Read all answers, including unchecked fields, even when the mail client strips the form tag. */
    grabFormAnswers(formName) {
        return this.withinContent(async content => {
            const form = `${content} form[name="formMailForm-${formName}"]`;
            // TempMail Plus keeps WebJET's outer div but removes the form inside it.
            const answers = content === "body" ? `${form}, body > div:only-child:not(:has(form))` : form;
            await I.waitForElement(answers, 10);
            return I.grabHTMLFrom(answers);
        });
    },

    getContentSelector() {
        var provider = this.getTempmailProvider();
        if (provider && provider.getContentSelector) {
            return provider.getContentSelector();
        }
        return "";
    },

    getSubjectSelector() {
        var provider = this.getTempmailProvider();
        if (provider && provider.getSubjectSelector) {
            return provider.getSubjectSelector();
        }
        return "";
    },

    /**
     * Vymaže všetky e-maily.
     * Je potrebné zavolať TempMail.login() predtým
     */
    async destroyInbox(emailAddress = null) {
        var provider = this.getTempmailProvider();
        if (provider) {
            return provider.destroyInbox(emailAddress);
        }
    },

    checkAttachments(attachmentsNames = []) {
        var provider = this.getTempmailProvider();
        if (provider) {
            return provider.checkAttachments(attachmentsNames);
        }
    }
}
